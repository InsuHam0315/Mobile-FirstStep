# Development and verification

Use the [project documentation](../README.md) for app setup and the [module index](../modules/README.md) for implementation entry points.

## Working on a change

1. Identify the relevant feature and the reviewed Git revision. Use the [task and verification ledger](tasks.json) for the recorded scope, tested inputs and remaining limits of each checkpoint.
2. Follow the [repository instructions](../../AGENTS.md), [implementation sequence](IMPLEMENTATION_FIRST.md) and [UI boundaries](UI_BOUNDARIES.md). The [routing guide](ROUTING.md) describes ownership when multiple workers share a change.
3. Review the diff and run the checks relevant to the change. For Android implementation changes, use the [verification script](../../scripts/verify.ps1) and exercise affected routes. Record physical-device, emulator and server results separately.
4. Follow the [integration procedure](INTEGRATION.md), [commit conventions](BRANCH_COMMITS.md) and [branch journal workflow](NOTION_WORKFLOW.md) when publishing.

## Looking up earlier work

The H-prefixed scope documents capture a particular development phase. [Handoffs](handoffs/), [reviews](reviews/) and [evidence](evidence/) retain the decisions and results for those revisions. Read them with their recorded commit and date. For example, the current source of the software office mission is the [field tour module](../modules/software-field-tour/README.md); the [original game scope](CORE_GAME_SCOPE.md) describes the earlier episode design.

For repository worktree tooling, run these read-only commands from the repository root:

```powershell
python scripts/harness.py check
python scripts/harness.py status
```
