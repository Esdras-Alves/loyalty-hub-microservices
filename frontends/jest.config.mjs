/** @type {import('jest').Config} */
export default {
  testEnvironment: 'jsdom',
  testMatch: ['**/*.test.ts?(x)'],
  modulePathIgnorePatterns: ['/dist/'],
  setupFiles: ['<rootDir>/jest.polyfills.ts'],
  setupFilesAfterEnv: ['<rootDir>/jest.setup.ts'],
  transform: {
    '^.+\\.tsx?$': [
      '@swc/jest',
      {
        jsc: {
          target: 'es2023',
          parser: { syntax: 'typescript', tsx: true },
          transform: { react: { runtime: 'automatic' } },
        },
      },
    ],
  },
  moduleNameMapper: {
    '\\.module\\.css$': 'identity-obj-proxy',
  },
  collectCoverageFrom: ['{apps,packages}/*/src/**/*.{ts,tsx}', '!**/main.tsx', '!**/*.test.*'],
  coverageThreshold: { global: { lines: 80, statements: 80 } },
};
