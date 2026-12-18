import tseslint from 'typescript-eslint';
import astro from 'eslint-plugin-astro';

// UX-24 (docs/design.md; spec 0004, R-2): a style attribute cannot use the SCSS tokens, so it may
// not set a colour, a font family or a spacing property. Hyphens are optional so camelCase keys
// match too; a value whose properties cannot be read statically is refused whatever it sets.
// Spec 0005: image and filter properties (and their -webkit- spellings) can carry a colour through a
// gradient or a drop-shadow, so they are refused by key, whatever the value.
const UX24_PROPS =
  '(color|background(-?color)?|border(-?(top|right|bottom|left|block|inline)(-?(start|end))?)?(-?color)?' +
  '|outline(-?color)?|fill|stroke|box-?shadow|text-?shadow|text-?decoration(-?color)?|caret-?color' +
  '|accent-?color|column-?rule(-?color)?|font(-?family)?|margin[a-z-]*|padding[a-z-]*|inset[a-z-]*' +
  '|(row-?|column-?)?gap|top|right|bottom|left' +
  '|(-?webkit-?)?(background-?image|border-?image[a-z-]*|mask[a-z-]*|filter|backdrop-?filter|list-?style(-?image)?))';
const STYLE =
  ':matches(JSXAttribute, AstroTemplateLiteralAttribute, AstroShorthandAttribute)[name.name=/^style$/i]';
const message =
  'UX-24: colours, font families and spacing come only from tokens in src/styles/_tokens.scss; ' +
  'a style attribute cannot use them, use a class (docs/design.md)';
const OBJECT = `${STYLE} > JSXExpressionContainer > ObjectExpression`;

export default [
  { ignores: ['dist/', '.astro/', 'node_modules/'] },
  ...tseslint.configs.strict,
  ...astro.configs.recommended,
  {
    files: ['**/*.astro'],
    rules: {
      'no-restricted-syntax': [
        'error',
        ...[
          `${STYLE} > Literal[value=/(^|;)\\s*${UX24_PROPS}\\s*:/i]`,
          `${OBJECT} > Property[key.name=/^${UX24_PROPS}$/i]`,
          `${OBJECT} > Property[key.value=/^${UX24_PROPS}$/i]`,
          `${OBJECT} > Property[computed=true]`,
          `${OBJECT} > SpreadElement`,
          `${STYLE} > JSXExpressionContainer > :not(ObjectExpression)`,
        ].map((selector) => ({ selector, message })),
        {
          // postcss-html skips lang="sass" and lang="less" blocks, so stylelint never sees them.
          selector:
            'JSXOpeningElement[name.name="style"] > JSXAttribute[name.name=/^lang$/i]:not([value.value=/^(scss|css)$/i])',
          message:
            'UX-24: a style block uses lang="scss" or plain CSS, so the token lint can read it (docs/design.md)',
        },
      ],
    },
  },
];
