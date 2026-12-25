import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { preview } from 'vite'

// Serve only the built files, without the development API proxy or .env files.
const index = await readFile('dist/index.html', 'utf8')
const server = await preview({
  configFile: false,
  envDir: false,
  preview: { host: '127.0.0.1', port: 0 },
})

try {
  const { port } = server.httpServer.address()
  const origin = `http://127.0.0.1:${port}`

  async function check(path, contentType) {
    const response = await fetch(origin + path, {
      redirect: 'error',
      signal: AbortSignal.timeout(5000),
    })
    assert.equal(response.status, 200, `${path} returned HTTP ${response.status}`)
    assert.match(response.headers.get('content-type') ?? '', contentType, `Unexpected type for ${path}`)
    const body = await response.text()
    assert.ok(body.length, `Empty response for ${path}`)
    console.log(`OK  ${path}`)
    return body
  }

  for (const path of ['/', '/hospitals']) {
    const html = await check(path, /^text\/html/i)
    assert.equal(html, index, `${path} did not serve the built index`)
  }

  // Vite fingerprints file names, so discover them from this build's HTML.
  const assets = Array.from(index.matchAll(/(?:src|href)="(\/assets\/[^"]+\.(?:js|css))"/g), match => match[1])
  assert.ok(assets.some(path => path.endsWith('.js')), 'Missing JavaScript entry')
  assert.ok(assets.some(path => path.endsWith('.css')), 'Missing stylesheet')
  for (const path of assets) {
    await check(path, path.endsWith('.js') ? /^(?:text|application)\/javascript/i : /^text\/css/i)
  }
} finally {
  await server.close()
}
