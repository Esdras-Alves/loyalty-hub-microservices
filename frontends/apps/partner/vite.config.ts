import { defineApp } from '../../vite.shared';

export default defineApp({ name: 'partner', port: 5182, exposes: { './App': './src/App.tsx' } });
