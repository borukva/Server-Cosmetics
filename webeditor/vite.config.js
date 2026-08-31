import { readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vite';

const projectRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const configRoot = path.join(projectRoot, 'run', 'config', 'ServerCosmetics');
const configFiles = ['CosmeticsGUI.yml', 'ItemSkinsGUI.yml'];

function localConfigs() {
  const middleware = async (request, response, next) => {
    const url = new URL(request.url, 'http://localhost');

    if (url.pathname === '/api/configs') {
      try {
        const configs = Object.fromEntries(
          await Promise.all(configFiles.map(async (name) => [name, await readFile(path.join(configRoot, name), 'utf8')]))
        );
        response.setHeader('Content-Type', 'application/json; charset=utf-8');
        response.end(JSON.stringify({ path: 'run/config/ServerCosmetics', configs }));
      } catch (error) {
        response.statusCode = 500;
        response.end(error.message);
      }
      return;
    }

    if (url.pathname.startsWith('/api/assets/')) {
      const relativePath = decodeURIComponent(url.pathname.slice('/api/assets/'.length));
      const assetPath = path.resolve(configRoot, 'Assets', relativePath);
      const assetsRoot = path.resolve(configRoot, 'Assets') + path.sep;
      if (!assetPath.startsWith(assetsRoot)) {
        response.statusCode = 403;
        response.end('Invalid asset path');
        return;
      }
      try {
        response.setHeader('Content-Type', assetPath.endsWith('.png') ? 'image/png' : 'application/octet-stream');
        response.end(await readFile(assetPath));
      } catch {
        response.statusCode = 404;
        response.end('Asset not found');
      }
      return;
    }

    next();
  };

  return {
    name: 'server-cosmetics-local-configs',
    configureServer(server) {
      server.middlewares.use(middleware);
    },
    configurePreviewServer(server) {
      server.middlewares.use(middleware);
    }
  };
}

export default defineConfig({ plugins: [localConfigs()] });
