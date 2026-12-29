# Workflow

## Tickets

Ticket format and codes are described in [docs/specs/issues](specs/issues/README.md). At the start of a sprint, the validated tickets are committed to its folder and published as issues. Only the current sprint has issues. Progress is read from the milestone of the sprint.

## Life of a ticket

1. **Read** the ticket, the documents it names and [the Definition of Done](../.github/DEFINITION_OF_DONE.md).
2. **Check dependencies**: every ticket in `depends_on` is merged.
3. **Branch** in your own git worktree, from an up-to-date `main`, named as in [CONTRIBUTING.md](../CONTRIBUTING.md#branches).
4. **Test first**: write the test, run it, see it fail for the expected reason.
5. **Code** what the ticket asks, nothing more.
6. **Check** with the commands in [CONTRIBUTING.md](../CONTRIBUTING.md#checks).
7. **Review** the diff with [the review grid](review.md) and fix what it finds.
8. **Open the pull request** with the template. Say what was not verified. Every pull request carries the `area:` label and the milestone of its ticket: `gh pr create --label "area:<area>" --milestone "<release>"`.
9. **Hand over for merge** under the merge rule. The merged pull request closes its issue: its description says `Closes #N`. A ticket with steps left after the merge says `Refs #N` instead, and its issue is closed by hand once those steps are done.

## Parallel work

- One git worktree per agent.
- Two tickets that change the same files never run in parallel. Each ticket lists its files; if a ticket needs more, check the other open work first.
- Before merging, bring the branch up to date with `main` and run the checks again.

## Merge rule

Squash merge, one pull request at a time, once:

- `CI gate` is green on its last commit, and on `main` unless this pull request repairs it;
- the review has no open Critical or Warning finding, on that commit or on one with the same patches (`git range-diff`);
- the commit author, the `area:` label and, for a ticket, the milestone are right.

A check that CI does not run is run locally and reported in the pull request. Never push to `main` directly.

The agent that wrote a pull request never merges it. The maintainer merges, or the orchestrator they delegate to.
