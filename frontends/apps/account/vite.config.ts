import { defineApp } from '../../vite.shared';

export default defineApp({ name: 'account', port: 5181, exposes: { './App': './src/App.tsx' } });
