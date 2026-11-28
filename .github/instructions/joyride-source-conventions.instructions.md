---
description: 'Joyride extension source code conventions — async patterns, state management, namespace separation, and naming. Supplements universal Clojure patterns with Joyride-specific rules.'
applyTo: 'src/joyride/**,test/joyride/**'
---

# Joyride Source Conventions

## Naming Conventions

- `function!` — side effects
- `function+` — returns promise
- `function!+` — both side effects and promise
- `function?` — predicate
- `!atom-name` — atom (e.g., `!app-db`, `!db`, `!last-ns`)
- `defn-` — private helpers

## Async Convention

- Extension source code: ClojureScript's `^:async` fns and `await`, with `try`/`catch` for failures. `src` and `test` don't require `promesa.core`, and clj-kondo reports it when they do.
- A fn that returns a promise has a `+` name, and returns a promise on all its paths, or on none.
- An `^:async` fn awaits the promises whose results it needs, and puts a `.catch` on the ones it starts without waiting. A notification that only tells someone something is started, never awaited or returned.
- `binding`, `sci/binding` and `sci/with-bindings` wrap synchronous code only: bind, evaluate, leave the binding, then await.
- User scripts: SCI async/await (`^:async` + `await`) — Promesa only for advanced combinators
- The promise checks in `.clj-kondo/hooks/promises.clj` report a missing `await`, an `await` inside a binding, a dropped promise, a promise used as a truth value, a promise fn handed to `swap!` and the like, a `.then` where `await` would do, and a fn returning a promise without its `+`. A wrong report is silenced with `#_{:clj-kondo/ignore [:joyride/<type>]}` on the whole `defn`. An annotation on a form inside it doesn't reach the hook's findings.

## State Management

- App state in `db/!app-db` central atom
- Domain state in isolated atoms (`when-contexts/!db`, `nrepl/!db`)
- Access via accessor functions: `(db/extension-context)`, `(db/invoked-script)` — never direct deref in helpers
- Pass data explicitly to helper functions — helpers must not access atoms directly
- Deprecated accessors: `^{:deprecated "version"}` metadata with migration path documented

## Pure/Impure Separation

- Pure logic in sub-namespaces: `lm.eval.core` (pure), `lm.eval.validation` (pure), `lm.evaluation` (side effects)
- Pure namespaces: no VS Code requires, unit testable, deterministic
- Impure namespaces: VS Code + extension context dependent, integration testable

## VS Code API Preference

- File operations: `vscode/workspace.fs` over `node/fs` (remote-friendly)
- Always push disposables to `context.subscriptions`
- Set when-context BEFORE creating dependent resources

## Error Handling

- User-facing boundaries: try/catch with error message or terminal output
- Optional integrations: no-op gracefully (e.g., `(when calva-available? ...)`)
- LM tool bracket validation: reject unbalanced before eval
- Errors always visible somewhere — never swallowed silently
