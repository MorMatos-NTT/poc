// @ts-check
const eslint = require('@eslint/js');
const { defineConfig } = require('eslint/config');
const tseslint = require('typescript-eslint');
const angular = require('angular-eslint');

// Hard-coded text lint: every user-visible string goes through Transloco (POLICY.md).
// Reports literal text nodes and literal text in user-facing attributes of Angular templates.
const TEXT_ATTRIBUTES = new Set(['alt', 'aria-label', 'aria-description', 'label', 'placeholder', 'title']);
const hasLetters = (value) => /\p{L}/u.test(String(value ?? ''));
const noHardcodedText = {
  meta: {
    type: 'problem',
    schema: [],
    messages: { hardcoded: 'Hard-coded text "{{text}}": use a Transloco key (POLICY.md, i18n).' },
  },
  create(context) {
    const report = (node, text) => context.report({ node, messageId: 'hardcoded', data: { text: String(text).trim() } });
    return {
      '*'(node) {
        const type = String(node.type).replace(/\$\d+$/, '');
        if (type === 'Text' && hasLetters(node.value)) report(node, node.value);
        if (type === 'TextAttribute' && TEXT_ATTRIBUTES.has(node.name) && hasLetters(node.value)) report(node, node.value);
      },
    };
  },
};

module.exports = defineConfig([
  {
    files: ['**/*.ts'],
    extends: [
      eslint.configs.recommended,
      tseslint.configs.recommended,
      tseslint.configs.stylistic,
      angular.configs.tsRecommended,
    ],
    processor: angular.processInlineTemplates,
    rules: {
      '@angular-eslint/directive-selector': [
        'error',
        {
          type: 'attribute',
          prefix: 'app',
          style: 'camelCase',
        },
      ],
      '@angular-eslint/component-selector': [
        'error',
        {
          type: 'element',
          prefix: 'app',
          style: 'kebab-case',
        },
      ],
    },
  },
  {
    files: ['**/*.html'],
    extends: [angular.configs.templateRecommended, angular.configs.templateAccessibility],
    plugins: { local: { rules: { 'no-hardcoded-text': noHardcodedText } } },
    rules: { 'local/no-hardcoded-text': 'error' },
  },
  {
    // Development-only user selector: never ships (replaced in the production build), so its text is the
    // one explicit exception to the hard-coded-text rule.
    files: ['src/app/dev/**/*.html'],
    rules: { 'local/no-hardcoded-text': 'off' },
  },
]);
