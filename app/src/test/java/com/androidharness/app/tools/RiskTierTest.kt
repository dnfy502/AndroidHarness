package com.androidharness.app.tools

import com.androidharness.app.agent.PermissionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskTierTest {

    @Test fun readOnlyShellCommands() {
        listOf(
            "ls -la",
            "cat README.md",
            "head -20 app.log | grep error",
            "grep -R TODO src && wc -l src/Main.kt",
            "find . -name '*.kt'",
            "git status",
            "git log --oneline -5",
            "git diff --stat",
            "git branch -a",
            "git remote -v",
            "pwd && echo done",
            "sort file.txt | uniq",
        ).forEach { command ->
            assertEquals("expected READ: $command", RiskTier.READ, ShellRisk.tier(command))
        }
    }

    @Test fun writesWhenTheCommandCanWrite() {
        listOf(
            "ls > files.txt",
            "echo hi >> notes.md",
            "ls && rm old.txt",
            "sort -o sorted.txt input.txt",
            "find . -name '*.tmp' -delete",
            "python3 build.py",
            "cd src && ls",
            "cat $(pwd)/README.md",
            "git branch new-branch",
            "git config user.name me",
            "sed -i 's/a/b/' file.txt",
            "ls | tee files.txt",
        ).forEach { command ->
            assertTrue("expected WRITE or worse: $command", ShellRisk.tier(command) != RiskTier.READ)
        }
    }

    @Test fun destructiveShellCommandsAreDangerous() {
        listOf(
            "rm -rf build",
            "rm -r old",
            "git push",
            "git push origin main",
            "git -C repo push origin feature",
            "git push > push.log",
            "sudo -u root rm -rf /tmp/x",
            "bash -c 'git push origin main'",
            "dd if=/dev/zero of=/dev/block/x",
            "mkfs.ext4 /dev/block/x",
            "chmod -R 777 .",
            "chown -R root:root /srv",
        ).forEach { command ->
            assertEquals("expected DANGEROUS: $command", RiskTier.DANGEROUS, ShellRisk.tier(command))
        }
    }

    @Test fun readRunsEverywhereButConfirmEverything() {
        assertFalse(RiskDecisions.asks(PermissionMode.CONFIRM_RISKY, RiskTier.READ))
        assertFalse(RiskDecisions.asks(PermissionMode.FULL_AUTO, RiskTier.READ))
        assertFalse(RiskDecisions.asks(PermissionMode.FULL_ACCESS, RiskTier.READ))
        assertTrue(RiskDecisions.asks(PermissionMode.CONFIRM_ALL, RiskTier.READ))
    }

    @Test fun writeAsksUntilAutoApprove() {
        assertTrue(RiskDecisions.asks(PermissionMode.CONFIRM_ALL, RiskTier.WRITE))
        assertTrue(RiskDecisions.asks(PermissionMode.CONFIRM_RISKY, RiskTier.WRITE))
        assertFalse(RiskDecisions.asks(PermissionMode.FULL_AUTO, RiskTier.WRITE))
        assertFalse(RiskDecisions.asks(PermissionMode.FULL_ACCESS, RiskTier.WRITE))
    }

    @Test fun dangerousAlwaysAsks() {
        PermissionMode.entries.forEach { mode ->
            assertTrue("expected ask in $mode", RiskDecisions.asks(mode, RiskTier.DANGEROUS))
        }
    }

    @Test fun folderGrantCoversItsTree() {
        assertTrue(ToolRisk.folderCovers("/work/src", "/work/src"))
        assertTrue(ToolRisk.folderCovers("/work/src", "/work/src/app/Main.kt"))
        assertFalse(ToolRisk.folderCovers("/work/src", "/work/src2/Main.kt"))
        assertFalse(ToolRisk.folderCovers("/work/src", "/work/other/Main.kt"))
    }
}
