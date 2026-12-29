# Orchestration

One session, the orchestrator, hands out the tickets of a sprint to agents, checks their work and merges it. The maintainer starts it with one sentence, "Orchestrate the next wave", which delegates to it the merges and the publication of the issues. An agent that was given a ticket or a review does not orchestrate.

Use a new session for each wave: a long conversation is read again at every step.

## Find what comes next

Update `main`, read [AGENTS.md](../AGENTS.md) and [the workflow](workflow.md), then look at the open pull requests and the issues of the oldest open milestone, with their comments, the `README.md` of that sprint and the worktrees. Take the first case that applies:

| State | Next step |
|---|---|
| Unfinished work of this sprint that does not wait for the maintainer: a pull request, a branch, a worktree, or a merged ticket, other than the release one, whose issue is still open | Finish it. Ask first if another session may still be on it. A worktree whose pull request is merged is only a leftover |
| No open milestone, or no ticket of its sprint on `main` | Ask for the specification, write the tickets in waves, have them reviewed and merged |
| Tickets without an issue | [Publish them](specs/issues/README.md#publishing-and-progress) |
| A ticket other than the release one can start | Run its wave. A ticket that waits for the maintainer holds back only those that depend on it |
| Only the release ticket is left | [End the sprint](#end-the-sprint) |

## Choose the agents

Each role goes to a new agent. Nobody reviews their own work.

| Work | Author | Reviewer |
|---|---|---|
| Find, count, summarise a long log | Haiku, changes nothing | |
| Documents, texts, small settings | Sonnet, medium | The orchestrator |
| Screens and ordinary features | Sonnet, medium | Sonnet, high |
| Sensitive: calculations, database, backup, import, network, signing, CI, dependencies, tickets | Sonnet, high | Opus, high |

An agent costs more than it saves for one search or one short file: run the command instead.

## Run a wave

At most three tickets at a time, under the rules of [parallel work](workflow.md#parallel-work). For each one:

1. **Hand it out**: the ticket, the files it may change, what is out of scope, how to build on this machine (one Gradle build at a time, with a memory limit), to commit early, and a report that gives a proof for each criterion and says what was not verified.
2. **Look for yourself**: read the diff and the screenshots. A report is not a proof. Tests must check what the user gets, not only the state behind it.
3. **Have it reviewed** on the exact commit. A reviewer may change the code to prove a doubt, then restores it. Ask for faults with a consequence, not for matters of style.
4. **Write the result on the pull request**: commit reviewed, open findings, what was not verified. Without this comment from the maintainer's account, a pull request is not reviewed.
5. **Send Critical and Warning findings back** to the author, then to the reviewer. After two rounds, hand the ticket to a new author or make it smaller. No finding is closed without its reviewer.
6. **Merge** under the [merge rule](workflow.md#merge-rule), then wait for `main` to be green before the next one.

Stop at the end of the wave with one report of ten lines at most: merged, in progress, blocked, expected from the maintainer. No message for each step.

## End the sprint

1. An Opus agent, high effort, reviews the whole sprint for what a single review cannot see: consistency between tickets, duplicated code, data loss, accessibility, vulnerable libraries. Its result goes on the release issue.
2. Fix the Critical and Warning findings in one ticket, reviewed like any other.
3. Merge the release ticket last and follow [Making a release](../CONTRIBUTING.md#making-a-release).
4. Once the maintainer has tried the published app, close the release issue and the milestone.

## Disturb the maintainer only for

A release, a trial on a phone, the signing key, an SDK licence, a repository setting, or a change of the specification or the product. Group the questions and go on with what they do not block.
