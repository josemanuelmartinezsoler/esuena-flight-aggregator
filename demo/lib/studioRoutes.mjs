import { readFile } from 'node:fs/promises';
import path from 'node:path';

export const STUDIO_PATH = '/__demo-studio/';

const CONTENT_TYPE_BY_EXTENSION = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.woff2': 'font/woff2',
};

// The studio page is served on the app's own origin so it can embed the dashboard in an iframe.
// nginx forbids framing (X-Frame-Options and frame-ancestors); those two headers are removed only
// inside this recording browser. The app and its nginx configuration stay untouched.
export async function installStudioRoutes(page, baseUrl, studioFilesByName) {
  await page.route(`${baseUrl}${STUDIO_PATH}**`, function serveStudioFile(route) {
    return fulfillWithStudioFile(route, studioFilesByName);
  });
  await page.route(`${baseUrl}/`, allowFramingOfTheDashboard);
}

async function fulfillWithStudioFile(route, studioFilesByName) {
  const requestedName = new URL(route.request().url()).pathname.replace(STUDIO_PATH, '');
  const filePath = studioFilesByName[requestedName];
  if (filePath === undefined) {
    await route.fulfill({ status: 404, body: 'Not found' });
    return;
  }
  const fileContent = await readFile(filePath);
  const contentType = CONTENT_TYPE_BY_EXTENSION[path.extname(filePath)];
  await route.fulfill({ status: 200, body: fileContent, headers: { 'content-type': contentType } });
}

async function allowFramingOfTheDashboard(route) {
  const originalResponse = await route.fetch();
  const headers = originalResponse.headers();
  delete headers['x-frame-options'];
  if (headers['content-security-policy'] !== undefined) {
    headers['content-security-policy'] = headers['content-security-policy'].replace("frame-ancestors 'none'", "frame-ancestors 'self'");
  }
  await route.fulfill({ response: originalResponse, headers });
}
