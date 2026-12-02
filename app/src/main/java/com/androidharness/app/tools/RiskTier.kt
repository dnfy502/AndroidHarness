package com.androidharness.app.tools

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * How much a tool call can change. READ runs freely except in Confirm
 * everything, WRITE asks while the mode says to ask, and DANGEROUS always
 * asks, including in Full access.
 */
enum class RiskTier { READ, WRITE, DANGEROUS }

/** The tool's own opinion, with `isReadOnly` as the fallback for untouched tools. */
fun Tool.riskTier(args: JsonObject): RiskTier =
    if (isReadOnly) RiskTier.READ else RiskTier.WRITE

/** `mcp__<server>__<tool>` -> server, for "Always allow this server". */
internal fun mcpServerOf(toolName: String): String? {
    if (!toolName.startsWith("mcp__")) return null
    val rest = toolName.removePrefix("mcp__")
    return rest.substringBefore("__", "").takeIf { it.isNotBlank() }
}

/**
 * Classifies one shell command. Conservative on purpose: every pipeline
 * segment, `&&`, `||`, `;` and background `&` part must be a known read-only
 * command. A redirection, command substitution, `tee` or an unknown command
 * makes the whole line WRITE; destructive commands are DANGEROUS.
 */
object ShellRisk {

    private val readOnlyCommands = setOf(
        "ls", "cat", "head", "tail", "less", "more", "wc", "grep", "egrep", "fgrep", "rg",
        "find", "stat", "file", "du", "df", "pwd", "echo", "printf", "which", "type", "tree",
        "sort", "uniq", "cut", "diff", "cmp", "basename", "dirname", "realpath", "readlink",
        "nl", "tac", "rev", "comm", "join", "fold", "tr", "seq", "column", "strings",
        "xxd", "od", "md5sum", "sha1sum", "sha256sum", "sha512sum", "cksum",
        "test", "[", "true", "false", "whoami", "id", "uname", "ps", "printenv",
        "cal", "uptime", "free", "lscpu", "getprop",
    )

    private val dangerousRmFlags = setOf("-r", "-R", "-rf", "-fr", "-Rf", "-fR", "--recursive")
    private val findActions = setOf(
        "-delete", "-exec", "-execdir", "-ok", "-okdir",
        "-fprint", "-fprint0", "-fprintf", "-fls",
    )

    fun tier(command: String): RiskTier {
        val cmd = command.trim()
        if (cmd.isEmpty()) return RiskTier.READ

        var highest = RiskTier.READ
        fun note(tier: RiskTier) {
            if (tier.ordinal > highest.ordinal) highest = tier
        }

        // Substitutions run another command; classify what is inside too.
        substitutionBodies(cmd).forEach { note(tier(it)) }

        if (cmd.contains("`") || cmd.contains("$(")) note(RiskTier.WRITE)
        // Any redirection can create or truncate a file. Treat it as a write
        // even when the target is /dev/null: the classifier stays simple.
        if (cmd.contains('>') || cmd.contains('<')) note(RiskTier.WRITE)

        for (segment in segments(cmd)) {
            note(segmentTier(tokens(segment)))
        }
        return highest
    }

    /** True for a short flag group such as `-rf` that contains [flag]. */
    private fun isShortFlagWith(token: String, flag: Char): Boolean =
        token.startsWith("-") && !token.startsWith("--") && token.drop(1).any { it == flag }

    /** Drops leading flags (and their values) from a wrapper such as sudo. */
    private fun skipFlags(tokens: List<String>, valueFlags: Set<String> = emptySet()): List<String> {
        var rest = tokens
        while (rest.isNotEmpty() && rest.first().startsWith("-")) {
            val flag = rest.first()
            rest = rest.drop(1)
            if (flag in valueFlags && rest.isNotEmpty()) rest = rest.drop(1)
        }
        return rest
    }

    /** Extracts the body of `$(...)` and backtick substitutions. */
    private fun substitutionBodies(command: String): List<String> {
        val bodies = mutableListOf<String>()
        var i = 0
        while (i < command.length) {
            if (command.startsWith("$(", i)) {
                var depth = 1
                var j = i + 2
                while (j < command.length && depth > 0) {
                    when (command[j]) {
                        '(' -> depth++
                        ')' -> depth--
                    }
                    j++
                }
                if (depth == 0) bodies += command.substring(i + 2, j - 1)
                i = j
            } else if (command[i] == '`') {
                val end = command.indexOf('`', i + 1)
                if (end > i) bodies += command.substring(i + 1, end)
                i = if (end > i) end + 1 else i + 1
            } else {
                i++
            }
        }
        return bodies
    }

    private fun segmentTier(rawTokens: List<String>): RiskTier {
        var args = rawTokens.dropWhile { token ->
            token.matches(Regex("""[A-Za-z_][A-Za-z0-9_]*=.*""")) || token == "!" || token == "command" || token == "builtin"
        }
        // Wrappers run what follows; classify the wrapped command, not the wrapper.
        while (true) {
            val head = args.firstOrNull()?.substringAfterLast('/')?.lowercase() ?: break
            args = when (head) {
                "sudo", "doas" -> skipFlags(args.drop(1), valueFlags = setOf("-u", "-g", "-p", "-C", "-h", "-r", "-t", "-U"))
                "nohup", "time", "exec" -> skipFlags(args.drop(1))
                "env" -> args.drop(1).dropWhile { it.contains('=') }
                else -> break
            }
        }
        if (args.isEmpty()) return RiskTier.READ
        val command = args.first().substringAfterLast('/').lowercase()
        val rest = args.drop(1)

        // A shell running a string is that string.
        if (command in setOf("sh", "bash", "zsh", "dash", "ash")) {
            val index = rest.indexOf("-c")
            if (index >= 0) return tier(rest.getOrNull(index + 1).orEmpty())
        }

        // Destructive regardless of where it appears.
        when {
            command == "dd" || command == "mkfs" || command.startsWith("mkfs.") -> return RiskTier.DANGEROUS
            command == "rm" && rest.any { it in dangerousRmFlags || isShortFlagWith(it, 'r') || isShortFlagWith(it, 'R') } ->
                return RiskTier.DANGEROUS
            command in setOf("chmod", "chown", "chgrp") && rest.any { it == "--recursive" || isShortFlagWith(it, 'R') } ->
                return RiskTier.DANGEROUS
        }

        if (command == "git") return gitTier(rest)
        if (command !in readOnlyCommands) return RiskTier.WRITE

        // Commands that are read-only only in some forms.
        return when (command) {
            "find" -> if (rest.any { it in findActions || it.startsWith("-exec") || it.startsWith("-ok") }) RiskTier.WRITE else RiskTier.READ
            "sort" -> if (rest.any { it == "-o" || it == "--output" || it.startsWith("--output=") }) RiskTier.WRITE else RiskTier.READ
            "tree" -> if (rest.any { it == "-o" || it.startsWith("--output") }) RiskTier.WRITE else RiskTier.READ
            "date" -> if (rest.any { it == "-s" || it == "--set" || it.startsWith("--set=") }) RiskTier.WRITE else RiskTier.READ
            "hostname" -> if (rest.isNotEmpty()) RiskTier.WRITE else RiskTier.READ
            "rg" -> if (rest.any { it == "--pre" || it.startsWith("--pre=") || it == "--pre-glob" }) RiskTier.WRITE else RiskTier.READ
            "uniq" -> if (rest.count { !it.startsWith("-") } > 1) RiskTier.WRITE else RiskTier.READ
            else -> RiskTier.READ
        }
    }

    private fun gitTier(args: List<String>): RiskTier {
        var i = 0
        while (i < args.size) {
            val token = args[i]
            when {
                token == "-C" || token == "-c" || token == "--git-dir" || token == "--work-tree" -> i += 2
                token.startsWith("--git-dir=") || token.startsWith("--work-tree=") || token == "--no-pager" -> i++
                token.startsWith("-c") && token.length > 2 -> i++
                token.startsWith("-") -> i++
                else -> break
            }
        }
        if (i >= args.size) return RiskTier.READ
        val sub = args[i].lowercase()
        val rest = args.drop(i + 1)
        val writesOutput = rest.any { it == "--output" || it.startsWith("--output=") || it == "-o" }

        return when (sub) {
            "push" -> RiskTier.DANGEROUS
            "status", "log", "diff", "show", "rev-parse", "describe", "ls-files", "ls-tree",
            "cat-file", "blame", "shortlog", "grep", "cherry", "whatchanged", "reflog" ->
                if (writesOutput) RiskTier.WRITE else RiskTier.READ
            "branch" -> {
                val positional = rest.filterNot { it.startsWith("-") }
                val allowedFlags = setOf("-l", "--list", "-a", "--all", "-r", "--remotes", "-v", "-vv",
                    "--verbose", "--show-current", "--no-color", "--color", "--column")
                if (positional.isNotEmpty() || rest.any { it !in allowedFlags }) RiskTier.WRITE else RiskTier.READ
            }
            "remote" -> when {
                rest.isEmpty() -> RiskTier.READ
                rest[0] in setOf("-v", "--verbose", "show", "get-url") -> RiskTier.READ
                else -> RiskTier.WRITE
            }
            "tag" -> when {
                rest.isEmpty() -> RiskTier.READ
                rest[0] == "-l" || rest[0] == "--list" || rest[0].startsWith("-n") -> RiskTier.READ
                else -> RiskTier.WRITE
            }
            "config" -> when (rest.firstOrNull()) {
                "--get", "--get-all", "--get-regexp", "--list", "-l" -> RiskTier.READ
                else -> RiskTier.WRITE
            }
            "stash" -> if (rest.firstOrNull() in setOf("list", "show")) RiskTier.READ else RiskTier.WRITE
            "worktree" -> if (rest.firstOrNull() == "list") RiskTier.READ else RiskTier.WRITE
            else -> RiskTier.WRITE
        }
    }

    /** Splits on `;`, newlines, `&&`, `||`, `|` and a lone `&`, outside quotes. */
    private fun segments(command: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        var i = 0
        while (i < command.length) {
            val c = command[i]
            if (quote != null) {
                current.append(c)
                if (c == quote) quote = null
                i++
                continue
            }
            when (c) {
                '\'', '"' -> { quote = c; current.append(c); i++ }
                '\\' -> {
                    current.append(c)
                    if (i + 1 < command.length) { current.append(command[i + 1]); i += 2 } else i++
                }
                ';', '\n', '\r' -> { out += current.toString(); current.clear(); i++ }
                '&', '|' -> {
                    out += current.toString(); current.clear()
                    if (i + 1 < command.length && command[i + 1] == c) i++
                    i++
                }
                else -> { current.append(c); i++ }
            }
        }
        out += current.toString()
        return out.filter { it.isNotBlank() }
    }

    /** Whitespace tokenizer with quotes removed; good enough for classification. */
    private fun tokens(segment: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        var i = 0
        while (i < segment.length) {
            val c = segment[i]
            when {
                quote != null -> {
                    if (c == quote) quote = null else current.append(c)
                    i++
                }
                c == '\'' || c == '"' -> { quote = c; i++ }
                c == '\\' && i + 1 < segment.length -> { current.append(segment[i + 1]); i += 2 }
                c.isWhitespace() -> {
                    if (current.isNotEmpty()) { out += current.toString(); current.clear() }
                    i++
                }
                else -> { current.append(c); i++ }
            }
        }
        if (current.isNotEmpty()) out += current.toString()
        return out
    }
}

/**
 * Tier -> decision table, kept pure so the policy can be tested without a run.
 * Grants, hooks and the per-tool mandatory cards are checked by the engine
 * before this table; this is the ordinary path.
 */
object RiskDecisions {
    fun asks(mode: com.androidharness.app.agent.PermissionMode, tier: RiskTier): Boolean = when (tier) {
        RiskTier.DANGEROUS -> true
        RiskTier.READ -> mode == com.androidharness.app.agent.PermissionMode.CONFIRM_ALL
        RiskTier.WRITE -> mode == com.androidharness.app.agent.PermissionMode.CONFIRM_ALL ||
            mode == com.androidharness.app.agent.PermissionMode.CONFIRM_RISKY
    }
}

/** Argument-aware tiering with a sensible default, used by the engine and the UI. */
object ToolRisk {

    private val alwaysDangerous = setOf(
        "pkg_install", "android_sdk_install", "app_settings_change", "app_plugins",
        "automation_create", "git_push", "github_create_pull_request",
    )

    fun tier(tool: Tool, args: JsonObject): RiskTier {
        val declared = tool.riskTier(args)
        return if (tool.name in alwaysDangerous) RiskTier.DANGEROUS else declared
    }

    /** Approval metadata that only depends on the call itself. */
    fun folderOf(tool: Tool, args: JsonObject): String? {
        if (tool.isReadOnly) return null
        val path = listOf("path", "file_path", "target_file", "from", "source")
            .firstNotNullOfOrNull { key -> (args[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull }
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        return path.substringBeforeLast('/', "").trimEnd('/').ifEmpty { "." }
    }

    fun mcpServerOf(toolName: String): String? = com.androidharness.app.tools.mcpServerOf(toolName)

    /** Absolute folder an edit targets, for a remembered folder grant. */
    fun folderTarget(route: WorkspaceToolRouting.Route, tool: Tool, args: JsonObject): String? {
        if (tool.isReadOnly) return null
        val raw = listOf("path", "file_path", "target_file", "to", "destination", "from", "source")
            .firstNotNullOfOrNull { key -> (args[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull }
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        val parent = raw.substringBeforeLast('/', "")
        val root = (route.binding?.fs ?: route.workspace).shellRoot
        return if (root != null) {
            java.io.File(root, parent.ifEmpty { "." }).canonicalFile.absolutePath
        } else {
            route.path(parent.ifEmpty { "." })
        }
    }

    /** True when [target] is [granted] or inside it. */
    fun folderCovers(granted: String, target: String): Boolean {
        val root = granted.trimEnd('/')
        return root.isNotEmpty() && (target == root || target.startsWith("$root/"))
    }
}
