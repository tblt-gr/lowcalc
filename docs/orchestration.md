# Orchestration

How a sprint is run with coding agents: one orchestrator hands out the tickets, checks the work and merges it. What each ticket goes through is in the [workflow](workflow.md); this page adds only what the orchestrator does around it.

## Roles

A role is given to a new agent, which starts with no memory of the others. Nobody reviews their own work.

| Role | Model and effort | Rights |
|---|---|---|
| Orchestrator | The session of the maintainer | Hands out, verifies, merges. Writes no ticket code |
| Author | Sonnet, medium | One ticket, in its own worktree, up to an open pull request with a green `CI gate` |
| Reviewer | Sonnet, high | Read only, one pull request at an exact commit |
| Sprint reviewer | Opus, high | Read only, the whole sprint |
| Helper | Haiku | Simple work with a clear answer: find files, list, count, summarise a log, gather the state |
| Maintainer | | Decides on the product, tries the app on a phone, approves each release, alone holds the signing key |

Use the cheapest role that is enough. A helper saves the context of the orchestrator when there is much to read; for one search or one short file, run the command directly. A helper never judges: no review, no ticket code, no decision to merge, and a fact that a decision rests on is checked again.

## Starting a sprint

1. Write the tickets from the approved specification, in waves: domain contracts and tables first, screens next. Each one must be enough for an author who has only the repository.
2. Have them reviewed like code, and merge them.
3. Create the milestone and [publish the issues](specs/issues/README.md#publishing-and-progress), once the maintainer approves.

## Running a wave

Start a new session for each wave, or when a session has grown long. Everything needed is in the repository and on GitHub, so nothing depends on what a session remembers, and the maintainer only has to say:

> Orchestrate the next wave.

The orchestrator finds the rest by itself, before it launches anything:

1. **Read** [AGENTS.md](../AGENTS.md), this page, the [workflow](workflow.md), the [review grid](review.md), then the `README.md` of the current sprint in [the tickets](specs/issues/README.md): the sprint is that of the oldest open milestone. Read them on an up-to-date `origin/main`.
2. **Look at the real state**: `main` and its CI, open pull requests, issues of the milestone, worktrees and their uncommitted work.
3. **Finish** what is unfinished. The next wave is the first one of the sprint with a ticket that is not merged. When none is left, [end the sprint](#ending-a-sprint).
4. **Say** in five lines what is about to start and what is expected from the maintainer, then start without waiting.

Then, for each ticket whose dependencies are merged, three at most at a time and never two that change the same files:

1. **Hand out** the ticket to a new author, with [the brief](#what-a-brief-contains).
2. **Verify** the result yourself: read the diff, look at the screenshots, check the numbers. A report is not a proof.
3. **Review** with a new agent, on the exact commit. The orchestrator does not tell it what to conclude.
4. **Fix**: Critical and Warning findings go back to the author, then to the same reviewer, which repeats the test that failed. After two rounds without success, the orchestrator settles it.
5. **Merge** under the [merge rule](workflow.md#merge-rule), one pull request at a time. Before it, check that:
   - the head is the commit that was reviewed, or a rebase of it with the same patches (`git range-diff`);
   - `CI gate` is green on that commit and on `main`. A run cancelled because a newer one replaced it does not count;
   - the author of the commits, the `area:` label and the milestone are right.
6. **Watch `main`** until its own run is green. Nothing is merged on a red `main`.

Stop at the end of the wave, with a report of ten lines at most: merged, in progress, blocked, expected from the maintainer.

## What a brief contains

| For the author | For the reviewer |
|---|---|
| The ticket, the documents to read, the files it may change | The exact commit and its base |
| What is out of scope, and who else is working on what | The points where a mistake would cost most |
| The commands to run, and how to run them on this machine | Leave to change the code to prove a doubt, then restore it |
| What to report: commit, CI run, each criterion with its proof, what was not verified | What to report: verdict, findings by [severity](review.md#severity), proved or inferred, what was not verified |

## Ending a sprint

1. **Review the whole sprint** with the sprint reviewer: figures, data loss, architecture, consistency between tickets done in parallel, code quality, accessibility, vulnerable libraries.
2. **Fix** every Critical and Warning finding in a ticket of its own, and the suggestions that make the code simpler. Review the fixes.
3. **Merge the release ticket last**, then follow [Making a release](../CONTRIBUTING.md#making-a-release). The maintainer approves the version, then tries the published APK.
4. **Close** the issue of the release and the milestone after that trial.

## The maintainer decides

- Anything that changes the specification or the product.
- Publishing the issues of a sprint, and each version.
- The signing key and the secrets: nobody else sees them or asks for them.
- Licences to accept and trials on a phone.

Group the questions, and continue with what they do not block.

## Traps

- **A green CI proves only what the tests look at.** Reviews of sprint 1 found faults behind passing tests. See each new test fail, and test what the user gets, not only the state behind it.
- **Parallel builds can exhaust the memory** and stop the machine. Run one Gradle build at a time, with a limit on its memory.
- **A session can stop at any time.** Authors commit early. After a stop, read the state of the worktrees before relaunching anything.
- **Parallel pull requests go out of date** at each merge. Merge the one that others wait for first.
- **A failed download is not a bug**: re-run the job, and find out why it was not cached if it happens again.
