// Muestra web/ en http://localhost:8820 contra la API de prueba (npm run gopet:dev en PranaAPI).
import { createReadStream, existsSync } from 'node:fs';
import { createServer } from 'node:http';
import path from 'node:path';

const dir = path.join(import.meta.dirname, 'web');
const TYPES = { '.html': 'text/html; charset=utf-8', '.css': 'text/css', '.js': 'text/javascript', '.svg': 'image/svg+xml' };
createServer((req, res) => {
  const name = new URL(req.url, 'http://localhost').pathname;
  if (name === '/GoPet.apk') return res.writeHead(307, { Location: 'https://github.com/GOTHY-SOFTWARE/GoPet/releases/latest/download/GoPet.apk' }).end();
  const file = path.join(dir, name === '/' ? 'index.html' : name.startsWith('/v/') ? 'view.html' : path.basename(name));
  if (!existsSync(file)) return res.writeHead(404).end();
  res.writeHead(200, { 'Content-Type': TYPES[path.extname(file)] ?? 'text/plain', 'Cache-Control': 'no-store' });
  createReadStream(file).pipe(res);
}).listen(8820, '127.0.0.1', () => console.log('http://localhost:8820'));
