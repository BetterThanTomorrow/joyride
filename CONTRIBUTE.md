# Contribute

A wonderful way to help the Joyride project is to be part of spreading the word about it. Please consider blogging, tweeting, publishing video content, etcetera, about this way to configure VS Code.

If you want to contribute to the quality and/or feature set of Joyride, helping us identify room for improvement is very welcome! If you want to contribute code, that is also highly appreciated. Please read below how we approach improvements to Joyride.

## Issue

Before writing any code, please create an issue first that describes the problem
you are trying to solve with alternatives that you have considered. A little bit
of prior communication can save a lot of time on coding. Keep the problem as
small as possible. If there are two problems, make two issues. When we
collectively agree on the problem and solution direction, it's time to move on
to a PR.

If the problem statement isn't clear, it's better to start with a
[Discussion](https://github.com/BetterThanTomorrow/joyride/discussions).

## PR

Follow up with a pull request Post a corresponding PR with the smallest change
possible to address the issue. Then we discuss the PR, make changes as needed
and if we reach an agreement, the PR will be merged.

Please do not use `git push --force` on your PR branch for the following reasons:

- It makes it more difficult for others to contribute to your branch if needed.
- It makes it harder to review incremental commits.
- Links (in e.g. e-mails and notifications) go stale and you're confronted with: this code isn't here anymore, when clicking on them.
- Your PR will be squashed anyway.

## Tests

Each bug fix, change or new feature should be tested well to prevent future
regressions.  Tests should be added to
[seatbelt-e2e/workspace-1/.joyride/src/integration_test](seatbelt-e2e/workspace-1/.joyride/src/integration_test)

We use [@vscode/test-electron](https://code.visualstudio.com/api/working-with-extensions/testing-extension) configured to spawn VS Code Insiders and run the tests in there. The test runner is written using Joyride.

Run the tests from the command line like so:

0. Build the extension (as per the [Development](#development) instructions)
1. `npm run integration-test`

This runs the tests headless in a Docker container, so you need Docker. The container downloads VS Code Insiders, starts it on a virtual display, runs the tests and then closes it. The first run also builds the image, which takes a few minutes. The tests run against the `out/` folder your build keeps compiled, so the container doesn't build anything itself.

To run the tests on your own machine instead, add `--local`: `npm run integration-test -- --local`. VS Code Insiders then opens on your desktop. (If some test results in an error, VS Code Insiders might be left hanging. You then need to force quit it.)

To run the tests in another VS Code-like editor, such as Cursor, give its executable with `--vscode-executable`, together with `--local`: `npm run integration-test -- --local --vscode-executable /Applications/Cursor.app/Contents/MacOS/Cursor`. The editor gets extensions and user data directories of its own, so the runs don't share them with VS Code Insiders. On this machine, the test `wrapper-fails-outside-every-window` fails when an editor window is open on the Joyride repo, since the wrapper then finds that window.

`out/` holds the watch's development build, and CI runs the tests against the release build. The release build is compiled with advanced optimizations, which rename the properties of JS objects that the compiler can't tell are JS objects. (That's how Joyride once lost track of Calva's API, in releases only.) To run the tests against a release build on your machine, use `bb integration-test-release`. It builds a release in `.tmp/release-extension/`, leaving `out/` to the watch, and passes its arguments on to `npm run integration-test`, so `bb integration-test-release --local` works too.

The tests run with a stand-in for Calva, [seatbelt-e2e/calva-stub](seatbelt-e2e/calva-stub/), which has Calva's extension id and records what Joyride logs to Calva's `repl.log()`. By default it answers as a Calva with the REPL Window as its only Output Destination, so Joyride's output goes to Joyride Output as well, as most tests expect. [calva_output_test.cljs](seatbelt-e2e/workspace-1/.joyride/src/integration_test/calva_output_test.cljs) shows how a test makes it print somewhere.

Some tests need the running extension and live in `test/joyride/*_host_tests.cljs`. Run them from the REPL connected to the [development](#development) extension host, with `(cljs.test/run-tests 'joyride.nrepl-host-tests)` and the like. They're async, so their results come after `run-tests` has returned, and don't show up as REPL output. To read them, collect them with `cljs.test/report` methods of your own. After a hot reload of the code they test, require the test namespaces again with `:reload`.

You can also run tests from the [development](#development) extension host. However, the test suite is designed to run with a special environment, to give it control over the user script content. This environment is set as part of the test run when run from the command line. If you run the tests from the REPL, some of them might not work, and _some of them might even mess with your user scripts content_. It's our recommendation to only run specific tests from the REPL and to use the command line for the full suite.

## Lint

`clojure -M:lint` (or `bb lint`) lints `src` and `test`, and CI runs it too. It fails on any finding, info level included, so keep it clean.

Besides clj-kondo's own linters, a hook in `.clj-kondo/hooks/promises.clj` checks how the source handles promises: a missing `await`, a dropped promise, a fn that returns a promise without its `+`, and a few more. The [source conventions](.github/instructions/joyride-source-conventions.instructions.md) say what it expects. Each check has a fixture in `dev/lint/fixtures`, and `clojure -M:lint` checks those too. A fixture is named after its finding type (`missing_await.cljs` for `:joyride/missing-await`), and ends each line that should be reported with `; R`. A new check needs its fixture, and its level in `.clj-kondo/config.edn`: off at the top level and on in the `joyride-source` group, so Joyride scripts aren't checked. Calva shows the hook's findings as you type.

NB: After you change the hook, restart clojure-lsp (**Calva: Restart clojure-lsp**). It reloads the namespace you changed, but not the ones that namespace requires, and until the restart it can show "Unable to resolve symbol" on every form.

## Development

We assume you are using [Calva](https://marketplace.visualstudio.com/items?itemName=betterthantomorrow.calva).

0. `npm i`
1. In VS Code, **Tasks: Run Task**, and pick **Watch**.
   - This starts the nREPL server
   - Wait for shadow-cljs to signal that building is done.
1. Start the extension in debug mode: <kbd>F5</kbd>
   - This starts the Extension Development Host
1. In the extension development host, issue the command **Calva: Start Joyride REPL and Connect**
1. Back in the Joyride project window: Connect the REPL to the nREPL server and the shadow-cljs build `:extension`

### About the two VS Code windows

When the Joyride project directory is open in VS Code, you will recognize this window by it's title bar, and the default Extension Development Host window is also recognizable this way.

![Joyride Development Exension Host](assets/joyride-development-windows.png)

In this screenshot the Joyride project window, with a Joyride-red title bar, is behind the extension development host window, with a Joyride-yellow title bar. (The status bar of the Joyride window is also red, because VS Code highlights it for being the window where the debug session is spawned and controlled from. It might be some other color on your machine, depending on what theme you use.)

### About the REPLs

You will have two REPLs.

1. One REPL in the Joyride project window
   - For developing Joyride itself.
   - This is a shadow-cljs REPL and the Joyride extension will hot reload as you save files (or you can just load changes in the REPL to update the extension).
1. Another REPL in the Extension Development Host window
   - This is the REPL of your Joyride under development.
   - This REPL will not hot reload anything based on files saved, you'll have to load changes in the REPL manually.

### About the default Extension Development project

By default, the debug extension host session opens up [the integration testing project](seatbelt-e2e/workspace-1/), which is part of this repository/project. (See [Tests](#tests) for more on the tests.) This makes it easy to test Joyride with relevant sample content, manually, or via integration test code. It also means that content you create or change there can be committed back to the repository. Please note that we want any Joyride content in this integration test project's `script` and `src` directories to be consumed by integration tests, so if you think some content should be added, please also add integration tests for it.

The launch configuration **Launch Extension w/ test project** opens [the test project](test-projects/example/) instead. When its window opens, it starts Joyride's nREPL server and connects Calva to it, and opens a Scittle tic-tac-toe in a Flare, with Calva connected to the Scittle REPL. Its `joyride-testing` skill is for an AI agent that tests the Joyride under development there.

## Feedback welcome

Please let us know how the development process works for you.

A great place to discuss Joyride development things is in the [#joyride](https://clojurians.slack.com/archives/C03DPCLCV9N) channel at [the Clojurians Slack](http://clojurians.net/).

Happy contributing! ❤️🙏