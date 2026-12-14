import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vite';

/**
 * Собирает TypeScript-модули в target/classes/static/dist.
 * Имена файлов фиксированные: Thymeleaf ссылается на /dist/main.js без хешей.
 */
export default defineConfig({
  base: '/dist/',
  build: {
    outDir: fileURLToPath(new URL('../target/classes/static/dist', import.meta.url)),
    emptyOutDir: true,
    rollupOptions: {
      input: {
        main: fileURLToPath(new URL('src/main.ts', import.meta.url))
      },
      output: {
        entryFileNames: '[name].js',
        chunkFileNames: '[name].js',
        assetFileNames: '[name].[ext]'
      }
    }
  }
});
