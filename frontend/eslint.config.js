import js from '@eslint/js'
import eslintConfigPrettier from 'eslint-config-prettier'
import pluginVue from 'eslint-plugin-vue'
import globals from 'globals'

/** unplugin-auto-import 注入的全局符号（与 src/auto-imports.d.ts 保持一致） */
const feedbackAutoImport = {
  message: 'readonly',
  confirmDialog: 'readonly'
}

export default [
  {
    ignores: ['dist', 'node_modules', 'coverage', 'src/auto-imports.d.ts', 'src/components.d.ts']
  },
  js.configs.recommended,
  ...pluginVue.configs['flat/recommended'],
  {
    files: ['**/*.{js,vue}'],
    languageOptions: {
      ecmaVersion: 'latest',
      sourceType: 'module',
      globals: {
        ...globals.browser,
        ...feedbackAutoImport
      }
    },
    rules: {
      'no-console': 'off',
      'no-empty': ['error', { allowEmptyCatch: true }],
      'vue/multi-word-component-names': 'off',
      'vue/attributes-order': 'warn',
      'no-unused-vars': [
        'error',
        {
          varsIgnorePattern: '^_',
          argsIgnorePattern: '^_',
          caughtErrorsIgnorePattern: '^_'
        }
      ]
    }
  },
  { files: ['e2e/**/*.mjs', 'tests/**/*.mjs'], languageOptions: { globals: globals.node } },
  eslintConfigPrettier
]
