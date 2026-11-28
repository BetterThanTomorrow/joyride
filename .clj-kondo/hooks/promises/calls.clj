(ns hooks.promises.calls
  "Which calls return promises, which calls handle a rejection, and which fns return promises."
  (:require [clj-kondo.hooks-api :as api]
            [clojure.string :as str]
            [hooks.promises.forms :as forms]))

(defn plus-name?
  "Returns true when `sym` names a `+` function."
  [sym]
  (let [n (name sym)]
    (and (not= "+" n)
         (str/ends-with? n "+"))))

(defn resolved
  "Returns the fully qualified symbol that `sym` resolves to in the current namespace, or nil."
  [sym]
  (when-let [{resolved-ns :ns resolved-name :name} (some->> sym (hash-map :name) api/resolve)]
    (symbol (str resolved-ns) (str resolved-name))))

(defn- promise-plus-fn?
  "Returns true when `sym` names a `+` function that returns a promise: one that doesn't resolve to a fn in `:joyride/not-promise-fns`."
  [config sym]
  (and (plus-name? sym)
       (not (contains? (:joyride/not-promise-fns config) (resolved sym)))))

(defn method-name
  "Returns the method name in `.method` or `obj.path.method`, or nil."
  [sym]
  (let [n (name sym)]
    (cond (str/starts-with? n ".") (subs n 1)
          (str/includes? n ".") (last (str/split n #"\."))
          :else nil)))

(def ^:private promesa-non-promise
  "The promesa fns that return something other than a promise."
  #{"resolve!" "reject!" "promise?" "thenable?" "resolved?" "rejected?" "pending?"
    "done?" "extract" "deferred?" "cancel!" "cancelled?"})

(def chain-syms
  "The promise methods that chain on the promise they're called on."
  '#{.then .catch .finally})

(def ^:private combinator-syms
  '#{js/Promise.all js/Promise.allSettled js/Promise.race js/Promise.any})

(def ^:private js-promise-syms
  (into combinator-syms '#{js/Promise. js/Promise.resolve js/Promise.reject js/fetch}))

(defn- promesa-sym?
  "Returns true when `sym` is a `p/` fn."
  [sym]
  (= "p" (namespace sym)))

(defn- thenable-sym?
  "Returns true when `sym` calls a method that returns a thenable: a VS Code method in `:joyride/thenable-methods`, a `workspace.fs.` method, or one of Node's `fs.promises` fns."
  [config sym]
  (or (str/includes? (name sym) "workspace.fs.")
      (str/includes? (name sym) "promises.")
      (contains? (:joyride/thenable-methods config) (method-name sym))))

(defn- promise-sym?
  "Returns true when a call to `sym` returns a promise."
  [config sym]
  (or (promise-plus-fn? config sym)
      (and (promesa-sym? sym)
           (not (contains? promesa-non-promise (name sym))))
      (contains? chain-syms sym)
      (contains? js-promise-syms sym)
      (thenable-sym? config sym)))

(defn promise-call
  "Returns the symbol of the call `node` makes when it returns a promise, or nil."
  [config node]
  (let [sym (forms/head-sym (forms/expand node))]
    (when (and sym (promise-sym? config sym))
      sym)))

(defn waits-for-args?
  "Returns true when a call to `sym` waits for the promises in its arguments: a promise chain, a `js/Promise` combinator, or a `p/` fn."
  [sym]
  (boolean (and sym
                (or (contains? chain-syms sym)
                    (contains? combinator-syms sym)
                    (promesa-sym? sym)))))

(defn- handled?
  "Returns true when the call `node` handles a rejection of the promise it is given. A `finally` passes the rejection on, so it is handled when its promise is."
  [node]
  (let [sym (forms/head-sym node)
        [_ target & handlers] (:children node)]
    (cond
      (contains? '#{.catch p/catch p/error p/handle} sym) true
      (= '.then sym) (>= (count handlers) 2)
      (contains? '#{.finally p/finally} sym) (boolean (some-> target forms/expand handled?))
      :else false)))

(defn dropped-call
  "Returns the symbol of the promise call `node` makes when nothing in it handles a rejection, or nil."
  [config node]
  (let [node (forms/expand node)]
    (when-not (handled? node)
      (promise-call config node))))

(defn promise-fn-description
  "Describes the fn `node` when it returns a promise, or returns nil."
  [config node]
  (let [sym (forms/head-sym node)
        [_ f & more] (:children node)]
    (cond
      (some->> (forms/token-sym node) (promise-plus-fn? config)) (str "Promise fn " (forms/token-sym node))
      (and (forms/fn-literal? node) (forms/async-fn? node)) "Async fn"
      (forms/fn-literal? node) (some->> (forms/fn-tails node)
                                        (some #(promise-call config %))
                                        (str "Fn returning a promise from "))
      (contains? '#{partial fnil complement} sym) (some->> (promise-fn-description config f)
                                                           (str "(" sym " ...) of "))
      (= 'comp sym) (some->> (cons f more)
                             (some #(promise-fn-description config %))
                             (str "(comp ...) of ")))))

(defn- chains-on?
  "Returns true when a form in `body` awaits or chains on `sym`, threading forms included."
  [sym body]
  (some (fn [node]
          (let [node (forms/expand node)]
            (and (contains? '#{await .then p/then p/chain} (forms/head-sym node))
                 (= sym (forms/token-sym (second (:children node)))))))
        (mapcat #(tree-seq (comp seq :children forms/expand) (comp :children forms/expand) %) body)))

(defn awaits-first-param?
  "Returns true when the `fn` `node` waits for its first param, as a reduce fn chaining on its accumulator."
  [node]
  (boolean (and (contains? '#{fn fn*} (forms/head-sym node))
                (some (fn [[params body]]
                        (some-> params :children first forms/token-sym (chains-on? body)))
                      (forms/fn-arities node)))))
