// UX-24 values inside Sass at-rule parameters (spec 0013, CB-2; docs/design.md UX-24).
// The core rules (color-no-hex, color-named, function-disallowed-list, the value allowed-list) read
// declarations only; this rule applies the same checks to @include arguments, @mixin/@function
// parameter defaults, @return expressions and @each lists. Sass colour functions are already refused
// everywhere by scss/function-disallowed-list. Off in src/styles/_tokens.scss (.stylelintrc.json).
import stylelint from 'stylelint';

const ruleName = 'local/ux24-at-rule-values';
const messages = stylelint.utils.ruleMessages(ruleName, {
  rejected: (what, word) =>
    `UX-24: ${what} "${word}" in a Sass at-rule parameter — colours and lengths come only from tokens in src/styles/_tokens.scss (docs/design.md)`,
});

const CSS_COLOUR_FUNCTIONS = new Set([
  'rgb',
  'rgba',
  'hsl',
  'hsla',
  'hwb',
  'lab',
  'lch',
  'oklab',
  'oklch',
  'color',
  'color-mix',
]);
// CSS Color 4 named colours; transparent and currentcolor are keywords without a palette value.
const NAMED_COLOURS = new Set(
  (
    'aliceblue antiquewhite aqua aquamarine azure beige bisque black blanchedalmond blue blueviolet brown ' +
    'burlywood cadetblue chartreuse chocolate coral cornflowerblue cornsilk crimson cyan darkblue darkcyan ' +
    'darkgoldenrod darkgray darkgreen darkgrey darkkhaki darkmagenta darkolivegreen darkorange darkorchid ' +
    'darkred darksalmon darkseagreen darkslateblue darkslategray darkslategrey darkturquoise darkviolet ' +
    'deeppink deepskyblue dimgray dimgrey dodgerblue firebrick floralwhite forestgreen fuchsia gainsboro ' +
    'ghostwhite gold goldenrod gray green greenyellow grey honeydew hotpink indianred indigo ivory khaki ' +
    'lavender lavenderblush lawngreen lemonchiffon lightblue lightcoral lightcyan lightgoldenrodyellow ' +
    'lightgray lightgreen lightgrey lightpink lightsalmon lightseagreen lightskyblue lightslategray ' +
    'lightslategrey lightsteelblue lightyellow lime limegreen linen magenta maroon mediumaquamarine ' +
    'mediumblue mediumorchid mediumpurple mediumseagreen mediumslateblue mediumspringgreen mediumturquoise ' +
    'mediumvioletred midnightblue mintcream mistyrose moccasin navajowhite navy oldlace olive olivedrab ' +
    'orange orangered orchid palegoldenrod palegreen paleturquoise palevioletred papayawhip peachpuff peru ' +
    'pink plum powderblue purple rebeccapurple red rosybrown royalblue saddlebrown salmon sandybrown ' +
    'seagreen seashell sienna silver skyblue slateblue slategray slategrey snow springgreen steelblue tan ' +
    'teal thistle tomato turquoise violet wheat white whitesmoke yellow yellowgreen'
  ).split(' '),
);

/** Splits at commas outside brackets, so a default like map.get($m, red) stays whole. */
function topLevelParts(text) {
  const parts = [];
  let depth = 0;
  let start = 0;
  for (let i = 0; i < text.length; i += 1) {
    const c = text[i];
    if (c === '(' || c === '[' || c === '{') depth += 1;
    else if (c === ')' || c === ']' || c === '}') depth -= 1;
    else if (c === ',' && depth === 0) {
      parts.push(text.slice(start, i));
      start = i + 1;
    }
  }
  parts.push(text.slice(start));
  return parts;
}

/** The part of an at-rule's params that carries values (names and loop variables left out). */
function valuePart(name, params) {
  if (name === 'include') {
    const open = params.indexOf('(');
    return open < 0 ? '' : params.slice(open + 1, params.lastIndexOf(')'));
  }
  if (name === 'each') {
    const at = params.search(/\sin\s/);
    return at < 0 ? '' : params.slice(at + 4);
  }
  if (name === 'mixin' || name === 'function') {
    // Defaults only: the text after each top-level "$param:" up to the next comma.
    const open = params.indexOf('(');
    if (open < 0) return '';
    const inner = params.slice(open + 1, params.lastIndexOf(')'));
    return topLevelParts(inner)
      .map((p) => (p.includes(':') ? p.slice(p.indexOf(':') + 1) : ''))
      .join(' ');
  }
  return params; // return
}

/** Raw colours and lengths in a value string; quoted strings skipped, interpolation delimiters dropped. */
export function findRawValues(text) {
  const found = [];
  let s = text.replace(/"(?:[^"\\]|\\.)*"|'(?:[^'\\]|\\.)*'/g, ' ').replace(/#\{|\}/g, ' ');
  for (const m of s.matchAll(/#[0-9a-fA-F]{3,8}\b/g)) found.push(['a hex colour', m[0]]);
  s = s.replace(/#[0-9a-fA-F]{3,8}\b/g, ' ');
  // Keyword-argument names ($name:) are names, not values.
  s = s.replace(/\$[\w-]+\s*:/g, ' ');
  for (const m of s.matchAll(/(^|[^\w$.-])([a-zA-Z][\w-]*)\s*\(/g)) {
    if (CSS_COLOUR_FUNCTIONS.has(m[2].toLowerCase()))
      found.push(['a colour function', `${m[2]}()`]);
  }
  // Whole words: a $-name, a hyphenated identifier and an ns.member each count as one word.
  for (const m of s.matchAll(/(?<![\w$.-])([a-zA-Z][\w-]*)(?![\w.(-])/g)) {
    if (NAMED_COLOURS.has(m[1].toLowerCase())) found.push(['a named colour', m[1]]);
  }
  // A number directly followed by a unit identifier or %, scientific notation read as a number.
  for (const m of s.matchAll(
    /(?<![\w$.-])(-?(?:\d+\.?\d*|\.\d+)(?:e[+-]?\d+)?)(%|[a-zA-Z]+(?![\w-]))/g,
  )) {
    if (m[2] !== '%' && /^e\d/i.test(m[2])) continue;
    found.push(['a raw length', m[0]]);
  }
  return found;
}

const rule = (primary) => (root, result) => {
  if (!stylelint.utils.validateOptions(result, ruleName, { actual: primary, possible: [true] }))
    return;
  root.walkAtRules(/^(include|return|mixin|function|each)$/i, (atRule) => {
    for (const [what, word] of findRawValues(valuePart(atRule.name.toLowerCase(), atRule.params))) {
      stylelint.utils.report({
        result,
        ruleName,
        node: atRule,
        message: messages.rejected(what, word),
        word,
      });
    }
  });
};
rule.ruleName = ruleName;
rule.messages = messages;

export default stylelint.createPlugin(ruleName, rule);
