(ns hooks.promises
  "The promise checks: how the fns and tests in Joyride's source handle promises."
  (:require [clj-kondo.hooks-api :as api]
            [hooks.promises.calls :as calls]
            [hooks.promises.forms :as forms]))

;; Where a form is

(defn- chained?
  "Returns true when the form with context `ctx` is inside the arguments of a call that waits for its promises."
  [ctx]
  (boolean (some (comp calls/waits-for-args? first) (:form/path ctx))))

(def ^:private binding-forms '#{binding sci/binding sci/with-bindings})

(defn- binding-around
  "Returns the binding form whose body holds the form with context `ctx`, or nil."
  [ctx]
  (some (fn [[sym index]]
          (when (and (contains? binding-forms sym) (> index 1))
            sym))
        (:form/path ctx)))

(defn- finding
  "Returns a finding of `finding-type` on `node`, with the message `parts` make."
  [node finding-type & parts]
  {:node node
   :type finding-type
   :message (apply str parts)})

;; Async fns

(defn- unawaited?
  "Returns true when the form with context `ctx` is in an `^:async` fn, where `await` doesn't wait for its value, outside a call that waits for its promises."
  [{:form/keys [async-fn? awaited?] :as ctx}]
  (and async-fn?
       (not awaited?)
       (not (chained? ctx))))

(defn- awaitable-call
  "Returns the symbol of the promise call `node` makes, or nil. `.then`, `.catch` and `.finally` are left to `:joyride/then-in-async`."
  [config node]
  (let [sym (calls/promise-call config node)]
    (when-not (contains? calls/chain-syms sym)
      sym)))

(defn- unawaited-calls
  "Returns a finding for each promise call in an `^:async` fn that `await` doesn't wait for, outside the arguments of a call that waits for its promises."
  [config forms]
  (for [[node ctx] forms
        :when (unawaited? ctx)
        :let [sym (awaitable-call config node)]
        :when sym]
    (finding node :joyride/missing-await
             "Not awaited: " sym " returns a promise. Wrap it in (await ...), "
             "or put a (.catch ...) on it to start it without waiting")))

(defn- awaits-in-bindings
  "Returns a finding for each `await` inside the body of a binding form in an `^:async` fn."
  [_config forms]
  (for [[node {:form/keys [async-fn?] :as ctx}] forms
        :when (and async-fn? (= 'await (forms/head-sym node)))
        :let [binding (binding-around ctx)]
        :when binding]
    (finding node :joyride/await-in-binding
             "await inside " binding " keeps the bindings in place while other code runs. "
             "Evaluate inside the binding, and await outside it")))

(defn- started-catch?
  "Returns true when `sym` is a `.catch` whose value is discarded, which starts a promise without waiting."
  [sym {:form/keys [statement?]}]
  (and statement? (= '.catch sym)))

(defn- then-to-await?
  "Returns true when `sym` is a `.then`, or a `.catch` or `.finally` used for its value, in an `^:async` fn."
  [sym {:form/keys [async-fn?] :as ctx}]
  (and async-fn?
       (contains? calls/chain-syms sym)
       (not (chained? ctx))
       (not (started-catch? sym ctx))))

(defn- then-message
  "Returns the message for a `.then`, `.catch` or `.finally` in an `^:async` fn."
  [sym]
  (if (= '.then sym)
    "Use await instead of .then in an ^:async fn"
    (str "Use try/" (subs (name sym) 1) " around await instead of " sym " in an ^:async fn")))

(defn- thens-in-async
  "Returns a finding for each `.then`, and each `.catch` or `.finally` used for its value, in an `^:async` fn."
  [_config forms]
  (for [[node ctx] forms
        :let [sym (forms/head-sym node)]
        :when (then-to-await? sym ctx)]
    (finding node :joyride/then-in-async (then-message sym))))

;; Truth values

(defn- assertion?
  "Returns true when `sym` resolves to `cljs.test/is` or `clojure.test/is`."
  [sym]
  (boolean (and sym
                (= "is" (name sym))
                (contains? '#{cljs.test/is clojure.test/is} (calls/resolved sym)))))

(defn- tested-forms
  "Returns the forms `node` uses as truth values: the tests of `if`, `if-not`, `when`, `when-not`, `cond` and `is`, and the arguments but the last of `and` and `or`."
  [node]
  (let [sym (forms/head-sym node)
        [_ & args] (:children node)]
    (case (if (assertion? sym) ::is sym)
      (if if-not when when-not ::is) (take 1 args)
      cond (take-nth 2 args)
      (and or) (butlast args)
      nil)))

(defn- promise-tests
  "Returns a finding for each promise call used as a truth value."
  [config forms]
  (for [[node] forms
        test-form (tested-forms node)
        :let [sym (calls/promise-call config test-form)]
        :when sym]
    (finding test-form :joyride/promise-as-test
             "Promise used as a truth value in " (forms/head-sym node) ": " sym
             " returns a promise, which is always truthy")))

;; Promise fns handed on

(defn- receiving
  "Returns a receiver for each of `syms`: where its fn goes among the arguments, the finding type, and what goes wrong."
  [syms index finding-type consequence]
  (zipmap syms (repeat {:receiver/index index
                        :receiver/type finding-type
                        :receiver/consequence consequence
                        :receiver/chains? (contains? '#{reduce reduce-kv .reduce} (first syms))})))

(def ^:private truthy "a promise is always truthy")

(def ^:private unwaited "nothing waits for the promises. Use doseq with await, or Promise.all")

(def ^:private accumulated "the accumulator becomes a promise. Await it in the fn to chain")

(def ^:private receivers
  "The fns that call the fn they're given and use what it returns right away."
  (merge
   (receiving '[swap! swap-vals!] 1 :joyride/promise-fn-passed "the atom gets a promise")
   (receiving '[update update-in] 2 :joyride/promise-fn-passed "the value becomes a promise")
   (receiving '[reduce reduce-kv] 0 :joyride/promise-fn-passed accumulated)
   (receiving '[.reduce] 1 :joyride/promise-fn-passed accumulated)
   (receiving '[sort-by group-by partition-by] 0 :joyride/promise-fn-passed "the keys become promises")
   (receiving '[.sort] 1 :joyride/promise-fn-passed "the comparator returns promises")
   (receiving '[mapcat] 0 :joyride/promise-fn-passed "the promises get concatenated as seqs")
   (receiving '[run!] 0 :joyride/promise-fn-passed unwaited)
   (receiving '[.forEach] 1 :joyride/promise-fn-passed unwaited)
   (receiving '[filter filterv remove some every? not-any? not-every? keep keep-indexed
                take-while drop-while split-with]
              0 :joyride/promise-as-test truthy)
   (receiving '[.filter .some .every .find .findIndex] 1 :joyride/promise-as-test truthy)))

(def ^:private chained-receivers
  "The receivers whose fn can be another of them, as in `(swap! a update :k f)`."
  '#{swap! swap-vals! update update-in})

(defn- passed-fn
  "Returns `[sym receiver fn-node]` for the fn a call to the receiver `sym` with `args` is given, or nil."
  [sym args]
  (when-let [{:receiver/keys [index] :as receiver} (receivers sym)]
    (let [f (nth args index nil)
          f-sym (forms/token-sym f)]
      (if (and (contains? chained-receivers sym)
               (contains? chained-receivers f-sym))
        (passed-fn f-sym (cons nil (drop (inc index) args)))
        [sym receiver f]))))

(defn- chaining-reduce?
  "Returns true when `receiver` reduces with the fn `f` chaining on its accumulator, which works."
  [{:receiver/keys [chains?]} f]
  (and chains? (calls/awaits-first-param? f)))

(defn- passed-promise-fns
  "Returns a finding for each fn returning a promise that is handed to a receiver."
  [config forms]
  (for [[node] forms
        :let [[sym receiver f] (passed-fn (forms/head-sym node) (rest (:children node)))]
        :when (not (chaining-reduce? receiver f))
        :let [what (some->> f (calls/promise-fn-description config))]
        :when what
        :let [{:receiver/keys [consequence] receiver-type :receiver/type} receiver]]
    (finding f receiver-type what " passed to " sym ": " consequence)))

;; Dropped promises

(defn- statement-drops
  "Returns a finding for each promise call in statement position in a plain fn that nothing handles."
  [config forms]
  (for [[node {:form/keys [async-fn? statement?]}] forms
        :when (and statement? (not async-fn?))
        :let [sym (calls/dropped-call config node)]
        :when sym]
    (finding node :joyride/dropped-promise
             "Dropped promise: " sym " returns a promise that nothing waits for or catches. "
             "Return it, or add (.catch ...)")))

(def ^:private callback-value-ignored
  "The fns that ignore what the callbacks they're given return."
  '#{.on .once .addListener .listen .close
     js/setTimeout js/setInterval js/setImmediate js/queueMicrotask js/Promise. p/create})

(defn- ignores-callback-value?
  "Returns true when a call to `sym` ignores what its callbacks return: the fns in `callback-value-ignored`, and VS Code's `onDid` and `onWill` events."
  [sym]
  (boolean (and sym
                (or (contains? callback-value-ignored sym)
                    (some->> (calls/method-name sym) (re-find #"^on(Did|Will)"))))))

(defn- plain-fn-literal?
  "Returns true when `node` is a `fn` or `#()` that isn't `^:async`."
  [node]
  (and (forms/fn-literal? node)
       (not (forms/async-fn? node))))

(defn- callback-drops
  "Returns a finding for each promise call that nothing handles in the tail of a plain callback whose caller ignores what it returns."
  [config forms]
  (for [[node] forms
        :let [caller (forms/head-sym node)]
        :when (ignores-callback-value? caller)
        callback (filter plain-fn-literal? (rest (:children node)))
        tail (forms/fn-tails callback)
        :let [sym (calls/dropped-call config tail)]
        :when sym]
    (finding tail :joyride/dropped-promise
             "Dropped promise: " sym " returns a promise that nothing waits for or catches, since "
             caller " ignores what its callback returns. Add (.catch ...)")))

(def ^:private mappers
  "The fns that collect what the fn they're given returns, and where the fn goes among their arguments."
  '{map 0, mapv 0, map-indexed 0, .map 1})

(defn- mapped-drops
  "Returns a finding for each `map` of a fn returning a promise in statement position, in plain and `^:async` fns alike."
  [config forms]
  (for [[node {:form/keys [statement?]}] forms
        :let [sym (forms/head-sym node)
              index (mappers sym)]
        :when (and statement? index)
        :let [f (forms/arg node index)
              what (some->> f (calls/promise-fn-description config))]
        :when what]
    (finding f :joyride/dropped-promise
             what " passed to " sym ", and the promises are dropped. "
             "Await them with Promise.all, or use doseq with await")))

(defn- dropped-promises
  "Returns a finding for each promise a fn starts and drops."
  [config forms]
  (concat (statement-drops config forms)
          (callback-drops config forms)
          (mapped-drops config forms)))

;; Names

(defn- promise-reason
  "Says why the `defn` `node` returns a promise, or returns nil when it doesn't."
  [config node]
  (if (forms/async-fn? node)
    "^:async"
    (some->> (forms/fn-tails node)
             (some #(calls/promise-call config %))
             (str "tail: "))))

(defn- fixed-name?
  "Returns true when something outside the source chooses the name in `name-node`: it is `^:export`, or in `:joyride/fixed-names`."
  [config ns name-node]
  (or (forms/meta-flag? :export name-node)
      (contains? (:joyride/fixed-names config)
                 (symbol (str ns) (str (forms/token-sym name-node))))))

(defn- suffix-checked?
  "Returns true when the `+` name rule applies to `node`: a `defn` or `defn-` whose name is free to change and lacks the `+`."
  [config ns node]
  (let [[head name-node] (:children node)
        fname (forms/token-sym name-node)]
    (boolean (and (contains? '#{defn defn-} (forms/token-sym head))
                  fname
                  (not (calls/plus-name? fname))
                  (not (fixed-name? config ns name-node))))))

(defn- unsuffixed-name
  "Returns a finding when the `defn` or `defn-` `node` returns a promise without a `+` name."
  [config ns node]
  (let [name-node (second (:children node))
        reason (when (suffix-checked? config ns node)
                 (promise-reason config node))]
    (when reason
      [(finding name-node :joyride/missing-plus
                (forms/token-sym name-node) " returns a promise (" reason ") without a + name")])))

;; The hook

(def ^:private form-checks
  "The checks of the walked forms, in the order their findings win when two report the same form."
  [unawaited-calls awaits-in-bindings thens-in-async promise-tests passed-promise-fns dropped-promises])

(defn- one-per-form
  "Returns the first of `findings` on each form."
  [findings]
  (map first (vals (group-by (comp meta :node) findings))))

(defn- register!
  "Registers `finding` with clj-kondo."
  [{:keys [node] :as finding}]
  (api/reg-finding! (merge (meta node) (dissoc finding :node))))

(defn- report!
  "Registers the first of `findings` on each form with clj-kondo."
  [findings]
  (run! register! (one-per-form findings)))

(defn check-fn
  "Runs the promise checks on a `defn`, `defn-` or `fn` form."
  [{:keys [node config ns]}]
  (let [forms (forms/walk-fn node)]
    (report! (concat (unsuffixed-name config ns node)
                     (mapcat #(% config forms) form-checks))))
  nil)

(defn check-test
  "Runs the promise checks on the body of a `deftest`, as the body of a plain fn."
  [{:keys [node config]}]
  (let [forms (forms/walk-body {:form/async-fn? false} (drop 2 (:children node)))]
    (report! (mapcat #(% config forms) form-checks)))
  nil)
