const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');

const page = path.join(__dirname, 'Halcyon.html');
const routes = new Set(['/', '/Halcyon.html', '/Halcyon-Home.html', '/Halcyon-Library.html']);
const headers = {
  'Content-Type': 'text/html; charset=utf-8',
  'Cache-Control': 'no-store',
  'Content-Security-Policy': "default-src 'none'; style-src 'unsafe-inline'; img-src data:; script-src 'unsafe-inline'; frame-ancestors 'none'",
};

function preview(req, res) {
  if (!routes.has(req.url.split('?')[0])) {
    res.writeHead(404).end();
    return;
  }
  fs.readFile(page, (error, html) => {
    if (error) {
      res.writeHead(500).end('Cannot read Halcyon.html');
      return;
    }
    res.writeHead(200, headers).end(html);
  });
}

// Older home and library bookmarks use the second port.
for (const port of [48679, 48678]) {
  const server = http.createServer(preview);
  server.on('error', error => console.error(error.message));
  server.listen(port, '127.0.0.1', () => {
    console.log('http://127.0.0.1:' + port + '/Halcyon.html');
  });
}
