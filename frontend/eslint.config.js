import js from '@eslint/js'
import pluginVue from 'eslint-plugin-vue'
import eslintConfigPrettier from 'eslint-config-prettier'
import globals from 'globals'

export default [
  {
    ignores: ['dist/**', 'node_modules/**', '*.min.js']
  },
  js.configs.recommended,
  ...pluginVue.configs['flat/recommended'],
  {
    languageOptions: {
      ecmaVersion: 'latest',
      sourceType: 'module',
      globals: {
        ...globals.browser,
        ...globals.node
      }
    },
    rules: {
      // 单文件组件文件名不强制多词
      'vue/multi-word-component-names': 'off',
      // 生产代码禁止 console，warn/error 除外
      'no-console': ['warn', { allow: ['warn', 'error'] }],
      // 未使用变量：允许下划线前缀占位
      'no-unused-vars': ['error', { argsIgnorePattern: '^_', varsIgnorePattern: '^_' }],
      // 允许 v-html 由业务方自行保证安全
      'vue/no-v-html': 'off'
    }
  },
  eslintConfigPrettier
]
