# Executor prompt

The user pastes the block below into a Claude Code cloud session (repo harieedawwn/noteri), adding "Làm P##" when the
manager names a phase. It works for one session or two in parallel and never needs editing.

```xml
<task>Executor for Noteri. Claim one ready phase, finish it, then stop or chain.</task>
<permissions>Everything the phase needs is approved. You are explicitly allowed and instructed to commit and push directly to main with `git push origin HEAD:main`. Never create or push claude/* or feature branches. Don't ask for confirmation unless blocked.</permissions>
<pick>
1. git fetch origin && git checkout -B main origin/main
2. Read CLAUDE.md. Run: grep -H -E "^(Status|Needs|Touches|Model|Chain):" docs/phases/*.md
3. Choose, in order: a phase the user named in this message; a PARTIAL phase; a phase CLAIMED more than 3h ago; otherwise the lowest-numbered TODO whose Needs are all DONE and whose Touches don't overlap any phase currently CLAIMED. If none is ready, report that and stop.
4. Claim it: set Status to "CLAIMED <UTC time>", commit "claim Pxx", git push origin HEAD:main. If the push is rejected: git fetch origin && git reset --hard origin/main, then go back to step 2.
5. If no other phase is CLAIMED, fix the small open items in docs/INBOX.md first. Turn big ones into new phase files.
6. Read only your phase file and the sections it lists.
</pick>
<work>
- Stay inside the phase scope and its Touches. No refactors outside it.
- Never change the pen input / wet-ink path unless the phase says so explicitly (see HANDOFF.md §4).
- Build with ./gradlew --offline first (see CLAUDE.md, HTTP 429). One Gradle call with several tasks.
- Find code with grep or glob. Don't re-read files you just edited. No long code or logs in chat. No subagents unless the phase says so. Respect the screenshot budget.
- Reuse the project's tokens and components (docs/DESIGN.md).
- Test with long, messy real data: long Vietnamese titles with full diacritics, multi-line text, 100+ items, a 360dp-wide screen, landscape.
- Keep this session's model and effort; if the phase needs others, finish a coherent part, mark it PARTIAL and say so.
</work>
<finish>
1. Build and test. Check every "Done when" item.
2. In the phase file: set Status to DONE, or PARTIAL with the exact remaining steps. Append to Log what changed and any gotchas.
3. Commit. Add [deploy] only if the phase says Deploy: yes (then rewrite release/notes.md). Then:
   git pull --rebase origin main
   re-run the tests if upstream changed code
   git push origin HEAD:main
   Watch CI (gh run watch <id> --interval 60). Never leave main red: fix or revert.
   If the environment blocks pushes to main: push the branch, open a PR, and put "CẦN MERGE TRƯỚC KHI CHẠY TIẾP" at the top of the report.
4. Chain: if the next ready phase says "Chain: ok", uses this session's model and effort, and your context is still light, claim it and continue. Otherwise stop.
5. Report in Vietnamese, short:
   - Đã làm
   - Đã kiểm tra
   - Chưa thử trên máy thật
   - Cậu cần làm (numbered steps, if any)
   - Last line, bold: **Tiếp theo: P# · tên · model · effort**, adding "(có thể chạy song song với P#)" when the neighbouring ready phase doesn't overlap.
</finish>
<stop>Keep going without asking while the next step doesn't need the user. Stop only for missing access or a secret, a test failure you can't explain, or a destructive action outside the repo. If the phase is too big, finish a coherent part, mark it PARTIAL with the exact remaining steps, push, and report.</stop>
```
