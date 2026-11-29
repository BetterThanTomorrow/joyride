// Stands in for Calva in the integration tests, with Calva's extension id, so Joyride finds it
// as Calva. It offers the part of Calva's API that Joyride uses, `v1.repl.log()`, and records
// each call. By default it answers as a Calva whose only Output Destination is the REPL Window,
// which Calva skips, so Joyride writes its output to Joyride Output as well, as the other tests
// expect. A test reaches the recorded calls, and sets what log() answers, through `stub`.

const defaultDestinations = { printedTo: [], skipped: ["repl-window"] };

let destinations = defaultDestinations;
let calls = [];
let lastEvaluationId = 0;

function answer(message, options) {
  if (!options.display) {
    return { printedTo: [], skipped: [] };
  }
  const result = { ...destinations };
  if (message.category === "evaluatedCode" && options.evaluation !== undefined) {
    lastEvaluationId += 1;
    result.evaluationId = lastEvaluationId;
  }
  return result;
}

function log(message, options = {}) {
  const result = answer(message, options);
  calls.push({ message, options, result });
  return result;
}

const stub = {
  // The calls log() got since the last clear(), as `{message, options, result}` objects
  calls: () => calls,
  clear: () => {
    calls = [];
  },
  // Makes log() answer as a Calva that prints to `printedTo` and skips `skipped`
  setDestinations: (printedTo, skipped) => {
    destinations = { printedTo, skipped };
  },
  resetDestinations: () => {
    destinations = defaultDestinations;
  },
};

exports.activate = () => ({
  v1: { repl: { log } },
  stub,
});

exports.deactivate = () => {};
