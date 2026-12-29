import { createReadStream } from 'node:fs';
import { stat } from 'node:fs/promises';
import { createServer } from 'node:http';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

// Serves the built live demo (demo/site) on localhost, for the checks and the video renderer.
const SITE_DIRECTORY = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', 'site');

const CONTENT_TYPE_BY_EXTENSION = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.woff2': 'font/woff2',
};

export async function startStaticServer() {
  const server = createServer(serveSiteFile);
  await new Promise(function listenOnAFreePort(resolve) {
    server.listen(0, '127.0.0.1', resolve);
  });
  const { port } = server.address();
  return {
    baseUrl: `http://127.0.0.1:${port}`,
    close() {
      return new Promise(function closeServer(resolve) {
        server.close(resolve);
      });
    },
  };
}

async function serveSiteFile(request, response) {
  const requestedPath = decodeURIComponent(new URL(request.url, 'http://localhost').pathname);
  const filePath = path.join(SITE_DIRECTORY, path.normalize(requestedPath));
  // Never serve anything outside demo/site, whatever the URL says.
  if (!filePath.startsWith(SITE_DIRECTORY + path.sep)) {
    response.writeHead(403).end();
    return;
  }
  try {
    const fileInfo = await stat(filePath);
    if (!fileInfo.isFile()) {
      throw new Error('Not a file');
    }
  } catch {
    response.writeHead(404).end();
    return;
  }
  const contentType = CONTENT_TYPE_BY_EXTENSION[path.extname(filePath)] ?? 'application/octet-stream';
  response.writeHead(200, { 'Content-Type': contentType });
  createReadStream(filePath).pipe(response);
}
