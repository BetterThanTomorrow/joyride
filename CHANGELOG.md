# Changelog

Changes to Joyride

## [Unreleased]

## [0.0.93] - 2026-11-29

- `joyride.core/slurp`, `joyride.core/load-file`, `joyride.flare/flare!+` and the extension API's `startNReplServer` return native promises
- The REPL and Joyride Output show what a promesa promise resolves to
- Fix: `joyride.core/load-file` resolves to `nil` when the loaded file ends in a promise that rejects with `nil`
- Fix: `joyride.flare/flare!+` returns before its panel exists
- Fix: Closing or reloading a window leaves Joyride's nREPL and MCP servers running and the nREPL port file behind
- Fix: Commands that show an error notification don't finish until the notification is dismissed
- Fix: An internal failure in an agent evaluation rejects the tool call instead of giving an error result
- Fix: Output goes to Joyride Output instead of being logged by Calva, regardless of setting

## [0.0.92] - 2026-11-27

- Fix: The nREPL server ignores the namespace a client evaluates in, and evaluates in whatever namespace the previous evaluation ended in
- Output moves to Calva's output destinations by default, new setting `joyride.useCalvaOutputDestinations`

## [0.0.91] - 2026-11-27

- The MCP server installs Joyride's skills in `~/.config/vscode-mcp/skills/joyride/` each time it starts, and its instructions tell agents where to find them.
- Fix: Starting or stopping the MCP server while it is still starting up, as it does at activation in Cursor, can leave it half started
- Fix: A skill description that is quoted in the skill's frontmatter is listed with YAML quotes retained
- Fix: `joyride_evaluate_code` ignores its `namespace` argument, and evaluates in whatever namespace the previous evaluation ended in
- Fix: `joyride_evaluate_code` doesn't treat a promesa promise, like the one `flare!+` returns, as a promise. When awaited, the value is printed without `#<Promise …>` around it, and when not awaited, a later rejection isn't logged
- Fix: **Joyride: Stop nREPL Server** never finishes when Calva or another client is connected, or when the port file is already gone, and Joyride then keeps treating the server as running
- Dependency bumps for scripting: SCI 0.15.60, rewrite-clj 1.3.59 and Replicant 2026.07.1

## [0.0.90] - 2026-11-25

- Fix: [Generated ECA config fails on Windows: ${env:HOME} is unset](https://github.com/BetterThanTomorrow/calva-backseat-driver/issues/74)

## [0.0.89] - 2026-11-22

- Support starting the MCP server without specififying port file for harnesses running inside VS Code

## [0.0.88] - 2026-11-20

- Fix: The REPL and **Joyride: Run Code** reports a promise rejected wrongly
- Fix: **Joyride: Run Code** prints errors twice in Joyride Output, and code that can't be read as internal error data
- Fix: A script whose promise rejects with `nil` is reported as successful

## [0.0.87] - 2026-11-20

- Fix: [Evaluating code that returns a promise fails with "No protocol method IWriter.-write"](https://github.com/BetterThanTomorrow/joyride/issues/283)

## [0.0.86] - 2026-10-19

- Update bundled skills with calva.jackIn knowledge

## [0.0.85] - 2026-09-19

- Fix: [Generated ECA config has hardcoded absolute path to MCP port file](https://github.com/BetterThanTomorrow/joyride/issues/280)

## [0.0.84] - 2026-09-19

- [Stop writing MCP port under .joyride](https://github.com/BetterThanTomorrow/joyride/issues/278)

## [0.0.83] - 2026-09-10

- [Prettify Joyride “owned” ECA config](https://github.com/BetterThanTomorrow/joyride/issues/277)

## [0.0.82] - 2026-09-09

- [Create MCP wrapper port files in a stable directory]https://github.com/BetterThanTomorrow/calva-backseat-driver/issues/276

## [0.0.81] - 2026-08-30

- [Write a vscode-mcp registry entry for the live Joyride window](https://github.com/BetterThanTomorrow/joyride/issues/274) (`joyride.mcp.enableRegistry`, default on).
- Fix: Recreate Joyride Output after the tab is closed, even when the host skips `Pseudoterminal.close()`.

## [0.0.80] - 2026-07-25

- Auto-register Joyride MCP with [ECA](https://eca.dev/) (project-local `.eca/config.json`) when `joyride.mcp.autoRegisterEca` is enabled (default `true`)
  - MCP stdio wrapper installed under `~/.config/joyride/joyride-mcp-server.js` for portable ECA and manual config

## [0.0.79] - 2026-07-21

- Add [babashka.fs](https://github.com/babashka/fs) as a built-in library (includes `with-temp-dir`)
- Levarage recent SCI updates to make Joyride more CLJS complete, adding:
  - `goog.math.Long`
  - `Math` (`js/Math`)
  - `clojure.core`: `write-all`, `MapEntry`, `Keyword`, `Symbol`, `PersistentVector`, `Cons`, `EmptyList`, `List`, `PersistentArrayMap`, `PersistentHashMap`, `PersistentTreeMap`, `Subvec`, `PersistentHashSet`, and `PersistentTreeSet`
- Make `joyride.core/slurp` handle http(s) urls

## [0.0.77] - 2026-07-17

- Update SCI to 0.15.56, which JIT-compiles interpreted function bodies to JavaScript at runtime, speeding up loops and numerical code

## [0.0.76] - 2026-07-07

- Remove the Human Input (`joyride_request_human_input`) AI tool
- Add an MCP server for Clojure exposing the Copilot tools to other AI agent harnesses
  - Including zero config MCP for Cursor

## [0.0.75] - 2026-05-08

- Make the nrepl server return promises resolved, inspired by Scittle

## [0.0.74] - 2026-05-02

- Bundle skills as `chatSkills` (bacause fixed in VS Code https://github.com/microsoft/vscode/pull/313749)

## [0.0.73] - 2026-04-29

- Update SCI to latest version, to get async/await for Joyride scripts
- Add `who` badge and rework info line in terminal output
- Log agent evaluations to Calva's output subscriber bus when Calva is installed
- Update bundled agent instructions

## [0.0.72] - 2025-12-20

- [AI: Restrict the depth and length of evaluation results returned to the agent](https://github.com/BetterThanTomorrow/joyride/pull/263)
- [Make url flares refresh when reusing the same key and url](https://github.com/BetterThanTomorrow/joyride/pull/265)
- [Make url flares background white, like Simple Browser](https://github.com/BetterThanTomorrow/joyride/pull/267)

## [0.0.71] - 2025-11-02

- Fix: [Hitting maximum stack size error when Evaluating Selection](https://github.com/BetterThanTomorrow/joyride/pull/218) (Works around a yet unfigured-out Promesa issue.)

## [0.0.70] - 2025-11-02

- **BREAKING CHANGE** - Fix: [Namespaces of namespaced keys don't survive flare/post-message!+](https://github.com/BetterThanTomorrow/joyride/pull/260)
- Fix: [Default user project creates misspelled `scripts` folder (`sripts`)](https://github.com/BetterThanTomorrow/joyride/pull/257)

## [0.0.69] - 2025-10-31

- Update SCI and sci.configs to latest commits; `f40ee1a6cf6c53b8271b41c101c3391773d67e76` and `aa84a1b4f1fe45735e5b748769309fc842f737c1` respectively.
- Fix: [Output lacks trailing newlines for `println`](https://github.com/BetterThanTomorrow/joyride/pull/253)

## [0.0.68] - 2025-10-25

- [Flares: Support using resources from Joyride User directory](https://github.com/BetterThanTomorrow/joyride/pull/251)

## [0.0.67] - 2025-10-22

- [Use pseudo terminal for evaluations and output, similar to Calva's repl](https://github.com/BetterThanTomorrow/joyride/pull/244)

## [0.0.66] - 2025-10-12

- [Provide Copilot instructions using the new VS Code API](https://github.com/BetterThanTomorrow/joyride/pull/245)
- Fix: [The autobalancing of AI evaluations sometimes silently breaks the code](https://github.com/BetterThanTomorrow/joyride/issues/247)

## [0.0.65] - 2025-10-07

- Fix: [Joyride 0.0.64 fails to activate](https://github.com/BetterThanTomorrow/joyride/pull/242)

## [0.0.64] - 2025-10-07

- [Flares: Add quick way to create webview content using hiccup](https://github.com/BetterThanTomorrow/joyride/pull/237)

## [0.0.63] - 2025-09-08

- [AI: Establish human language names for the tools](https://github.com/BetterThanTomorrow/joyride/pull/234)

## [0.0.62] - 2025-08-29

- [nREPL server: Implement `session-close` confirmation](https://github.com/BetterThanTomorrow/joyride/pull/233)

## [0.0.61] - 2025-08-22

- Fix: [load-file is still tampering with current ns. (Issue #229 not fixed)](https://github.com/BetterThanTomorrow/joyride/issues/231)

## [0.0.60] - 2025-08-22

- Fix (but then didn't): [`load-file` changes namespace to that of the loaded file's](https://github.com/BetterThanTomorrow/joyride/issues/229)

## [0.0.59] - 2025-08-22

- [Add `joyride.core/load-file` and `joyride.core/slurp`](https://github.com/BetterThanTomorrow/joyride/issues/226)

## [0.0.58] - 2025-08-18

- [Default content: Try downloaded from GitHub first](https://github.com/BetterThanTomorrow/joyride/issues/224)

## [0.0.57] - 2025-08-14

- [Balance brackets before evaluating code](https://github.com/BetterThanTomorrow/joyride/issues/222)

## [0.0.56] - 2025-08-12

- [Add a Human Intelligence Copilot tool](https://github.com/BetterThanTomorrow/joyride/issues/220)

## [0.0.55] - 2025-07-23

- Fix: [Joyride: Run Workspace Script... error on windows](https://github.com/BetterThanTomorrow/joyride/issues/183)

## [0.0.54] - 2025-07-03

- [Give the AI agent a tool for learning the basics about Joyride](https://github.com/BetterThanTomorrow/joyride/issues/214)
- [Give the AI agent a tool for helping the user to learn the basics about Joyride](https://github.com/BetterThanTomorrow/joyride/issues/215)

## [0.0.53] - 2025-06-28

- Fix: [Activation fails because `.gitignore` is created as a directory](https://github.com/BetterThanTomorrow/joyride/issues/212)

## [0.0.52] - 2025-06-28

- [Add commands for creating user scripts](https://github.com/BetterThanTomorrow/joyride/issues/207)
- [Add command for opening the User Joyride project](https://github.com/BetterThanTomorrow/joyride/issues/208)
- [Make the default User scripts project a Getting Started experience](https://github.com/BetterThanTomorrow/joyride/issues/210)
- [QA updates with the docs for API and examples](https://github.com/BetterThanTomorrow/joyride/issues/209) (Thanks @emmanuel-ferdman! 🙏 ❤️ 🎸)

## [0.0.51] - 2025-06-21

- Addressing: [Copilot often misuses the `waitForFinalPromise` parameter](https://github.com/BetterThanTomorrow/joyride/issues/205)

## [0.0.50] - 2025-06-20

- Fix: [The LM Tool is not capturing stdout, when waiting for promises](https://github.com/BetterThanTomorrow/joyride/issues/202)

## [0.0.49] - 2025-06-19

- [Only create Joyride content on demand](https://github.com/BetterThanTomorrow/joyride/issues/200)

## [0.0.48] - 2025-06-17

- Update readme with Copilot video

## [0.0.47] - 2025-06-13

- [Add access to user/global path to `joyride.core`](https://github.com/BetterThanTomorrow/joyride/issues/198)

## [0.0.46] - 2025-05-30

- Fix: [Copilot/the LLM gets stuck when the evaluation result is a promise](https://github.com/BetterThanTomorrow/joyride/issues/196)

## [0.0.45] - 2025-05-29

- [Add a language model (Copilot) tool for running Joyride code](https://github.com/BetterThanTomorrow/joyride/issues/188)

## [0.0.44] - 2024-08-06

- [Make requiring utils from `cljs.repl` work](https://github.com/BetterThanTomorrow/joyride/issues/188)

## [0.0.43] - 2024-02-12

- Add uuid constructor to sci

## [0.0.42] - 2024-01-19

- Bump SCI to [ad79a6c476affd1f8208efbfdba57992a68c8056](https://github.com/babashka/sci/commit/ad79a6c476affd1f8208efbfdba57992a68c8056) (from [39ce36540eb4c2c6adc74c23ea76ac6330ca7835](https://github.com/babashka/sci/commit/39ce36540eb4c2c6adc74c23ea76ac6330ca7835))
- More promesa.core support: Bump sci-configs to [3cd48a595bace287554b1735bb378bad1d22b931](https://github.com/babashka/sci.configs/commit/3cd48a595bace287554b1735bb378bad1d22b931) (from [0702ea5a21ad92e6d7cca6d36de84271083ea68f](https://github.com/babashka/sci.configs/commit/0702ea5a21ad92e6d7cca6d36de84271083ea68f))
- Bump rewrite-clj to 1.1.47

## [0.0.41] - 2023-12-13

- [Update `:source-aliases` recommendation in auto-created workspace `.joyride/deps.edn`](https://github.com/BetterThanTomorrow/joyride/issues/181)

## [0.0.40] - 2023-12-08

- [Conditional reader support](https://github.com/BetterThanTomorrow/joyride/issues/180)

## [0.0.39] - 2023-12-04

- [Add `tap>`, `add-tap`, and `remove-tap`](https://github.com/BetterThanTomorrow/joyride/issues/112)

## [0.0.38] - 2023-11-20

- Fix: [The `:joyride/user` workspace deps.edn only works for one user](https://github.com/BetterThanTomorrow/joyride/issues/176)

## [0.0.37] - 2023-11-20

- Fix: [Unwanted .joyride directory creation](https://github.com/BetterThanTomorrow/joyride/issues/174)

## [0.0.36] - 2023-11-19

- Remove pop up message about .joyride/deps.edn being created/updated

## [0.0.35] - 2023-11-18

- [Add deps.edn configs + instructions for full clojure-lsp support](https://github.com/BetterThanTomorrow/joyride/issues/170)

## [0.0.34] - 2023-11-17

- Fix: [The nrepl server croaks on eval messages containing the `ns` field](https://github.com/BetterThanTomorrow/joyride/issues/171)

## [0.0.33] - 2023-02-12

- [Add rewrite-clj as built-in CLJS library](https://github.com/BetterThanTomorrow/joyride/issues/150)
- Joyride dev: [Test the VSIX package in addition to from the filesystem](https://github.com/BetterThanTomorrow/joyride/issues/154)

## [0.0.32] - 2023-01-16

- [Make it easier to discover the full API of JavaScript objects/instances](https://github.com/BetterThanTomorrow/joyride/issues/147)

## [0.0.31] - 2023-01-15

- Fix: [Stopping nREPL server resolves without properly awaiting promises](https://github.com/BetterThanTomorrow/joyride/issues/146)

## [0.0.30] - 2023-01-06

- [Enable using JS files as user and workspace scripts](https://github.com/BetterThanTomorrow/joyride/issues/132)
- Fix: [Allow `js/require` to be used in joyride](https://github.com/BetterThanTomorrow/joyride/issues/134)
- Dev internals: [Add basic e2e tests for user scripts](https://github.com/BetterThanTomorrow/joyride/issues/136)
- Dev internals: [Ensure that Joyride's `cljs.test` actually runs tests](https://github.com/BetterThanTomorrow/joyride/issues/138)
- Fix: [Default user content places `my_lib.cljs` in `scripts` folder, should be in `src` folder](https://github.com/BetterThanTomorrow/joyride/issues/139)

## [0.0.29] - 2023-01-02

- Fix [Error `No context found` when evaluating `is` form](https://github.com/BetterThanTomorrow/joyride/issues/124)
- [Add e2e testing](https://github.com/BetterThanTomorrow/joyride/issues/125)
- Fix [Requiring a script that require a js file fails](https://github.com/BetterThanTomorrow/joyride/issues/128)
- Fix [Requiring npm modules by proxy fail](https://github.com/BetterThanTomorrow/joyride/issues/129)

## [0.0.28] - 2022-12-21

- [Document how to provide implementations of vscode/node interfaces](https://github.com/BetterThanTomorrow/joyride/issues/119)
- Add Hover Provider example
- [Upgrade to latest SCI](https://github.com/BetterThanTomorrow/joyride/issues/121)
- [Add `cljs.pprint`](https://github.com/BetterThanTomorrow/joyride/issues/122)

## [0.0.27] - 2022-12-06

- [Add `src` sub User and Workspace directories to the classpath](https://github.com/BetterThanTomorrow/joyride/issues/115)
- [Feature request: Enable requiring JavaScript files](https://github.com/BetterThanTomorrow/joyride/issues/117)

## [0.0.26] - 2022-11-28

- Fix: [v0.0.25 starts an nREPL server that Calva can't connect to](https://github.com/BetterThanTomorrow/joyride/issues/110)

## [0.0.25] - 2022-11-28

- Update SCI for performance improvements

## [0.0.24] - 2022-11-28

- Fix: [The nREPL server adds an extra newline to pretty printed results](https://github.com/BetterThanTomorrow/joyride/issues/108)

## [0.0.23] - 2022-11-22

- [Add ”Evaluate Selection” command](https://github.com/BetterThanTomorrow/joyride/issues/106)

## [0.0.22] - 2022-11-18

- [Make nREPL host address configurable](https://github.com/BetterThanTomorrow/joyride/issues/102)
- New default keyboard shortcut bindings:
  - `joyride.runCode`: `ctrl+alt+j space`
  - `joyride.runUserScript`: `ctrl+alt+j u`
  - `joyride.runWorkspaceScript`: `ctrl+alt+j w`
  - Fixes: [Default key bindings for running scripts are weird on Swedish keyboard layouts](https://github.com/BetterThanTomorrow/joyride/issues/104)
  - Fixes: [Run Workspace Script and Run User Script has the same default keybindings](https://github.com/BetterThanTomorrow/joyride/issues/100)

## [0.0.21] - 2022-10-22

- [Return results from `runCode` command](https://github.com/BetterThanTomorrow/joyride/issues/98)

## [0.0.20] - 2022-10-18

- [Bump SCI dependency](https://github.com/BetterThanTomorrow/joyride/pull/97)

## [0.0.19] - 2022-10-15

- [Add `clojure.zip`](https://github.com/BetterThanTomorrow/joyride/issues/93)
- [Add examples for using npm dependencies](https://github.com/BetterThanTomorrow/joyride/issues/94)
- [Bump promesa and add `promesa.core/doseq`](https://github.com/BetterThanTomorrow/joyride/issues/96)

## [0.0.18] - 2022-10-11

- [Support loading modules from npm](https://github.com/BetterThanTomorrow/joyride/issues/92)
- Fix: [Not disposing of disposables on dev reload](https://github.com/BetterThanTomorrow/joyride/issues/87)

## [0.0.17] - 2022-08-17

- Fix: [v0.0.16 is broken, no script using `promesa.protocols` works](https://github.com/BetterThanTomorrow/joyride/issues/85)

## [0.0.16] - 2022-08-16

- [Include `cljs.test`](https://github.com/BetterThanTomorrow/joyride/issues/76)
- Fix: [Joyride starts Calva even when not in a Clojure(script) workspace](https://github.com/BetterThanTomorrow/joyride/issues/84)

## [0.0.15] - 2022-06-01

- [Use separate namespaces for user and workspace activation scripts](https://github.com/BetterThanTomorrow/joyride/issues/73)

## [0.0.14] - 2022-05-31

- Add some logging when Joyride starts and finishes activating

## [0.0.13] - 2022-05-30

- [Less boilerplate-y require of APIs from VS Code extensions](https://github.com/BetterThanTomorrow/joyride/issues/71)

## [0.0.12] - 2022-05-18

- [Enable access to more `promesa.core` vars](https://github.com/BetterThanTomorrow/joyride/issues/68)

## [0.0.11] - 2022-05-15

- Fix: [`(require)` does not load ns from user script dir](https://github.com/BetterThanTomorrow/joyride/issues/38)
- [Add `my-lib` example to Getting Started user content](https://github.com/BetterThanTomorrow/joyride/issues/63)

## [0.0.10] - 2022-05-15

- [Make it easy to open scripts for editing](https://github.com/BetterThanTomorrow/joyride/issues/56)
- [Add Workspace script menu items for creating getting started content](https://github.com/BetterThanTomorrow/joyride/issues/57)

## [0.0.9] - 2022-05-11

- [Error when dismissing the scripts menu without selecting anything](https://github.com/BetterThanTomorrow/joyride/issues/24)
- Fix: [Better error report when a script isn't found](https://github.com/BetterThanTomorrow/joyride/issues/40)
- [nrepl: support pprinting eval results](https://github.com/BetterThanTomorrow/joyride/issues/49)
- Fix: [Joyride throws an error when activated in a window with no folder](https://github.com/BetterThanTomorrow/joyride/issues/51)
- [Create example user scripts if they are not present](https://github.com/BetterThanTomorrow/joyride/issues/52)
- [Don't unconditionally show the Joyride output channel on start](https://github.com/BetterThanTomorrow/joyride/issues/46)

## [0.0.8] - 2022-05-09

- [Enable guarding things from evaluation when loading file in the repl](https://github.com/BetterThanTomorrow/joyride/issues/4)
- [Don't automatically show the Joyride output channel when scripts run](https://github.com/BetterThanTomorrow/joyride/issues/36)
- [Remove `joyride.core/get-` prefixes](https://github.com/BetterThanTomorrow/joyride/issues/42)
- [Add `*1`, `*2`, `*3`, and `*e` REPL variables](https://github.com/BetterThanTomorrow/joyride/issues/43)

## [0.0.7] - 2022-05-06

- [Activation scripts](https://github.com/BetterThanTomorrow/joyride/issues/8)


## [0.0.6] - 2022-05-06

- [Give the scripts access to the Joyride extension context](https://github.com/BetterThanTomorrow/joyride/issues/33)

## [0.0.5] - 2022-05-06

- Fix [API call `startNReplServer` not honoring the `root-path` argument](https://github.com/BetterThanTomorrow/joyride/issues/32)

## [0.0.4] - 2022-05-05

- [API for starting the nREPL server](https://github.com/BetterThanTomorrow/joyride/issues/28)
- [`when` clause contexts for nREPL server](https://github.com/BetterThanTomorrow/joyride/issues/29)

## [0.0.3] - 2022-05-02

- [Add `joyride.core/*file*`](https://github.com/BetterThanTomorrow/joyride/issues/5)
- [Change name of command *Run Script* -> *Run Clojure Code*]((https://github.com/BetterThanTomorrow/joyride/issues/20))
- [Introduce User scripts](https://github.com/BetterThanTomorrow/joyride/issues/5)

## [0.0.2] - 2022-04-27

- Assorted fixes, e.g. [Joyride alerts a lot of nrepl server diagnostic](https://github.com/BetterThanTomorrow/joyride/issues/3)

## [0.0.1] - 2022-04-27

- [Joyride VS Code using Clojure](https://marketplace.visualstudio.com/items?itemName=betterthantomorrow.joyride)
  - Workspace scripts
  - nREPL server
