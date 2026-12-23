#!/usr/bin/env node
import fs from 'node:fs'
import path from 'node:path'

const ROOT = path.resolve(import.meta.dirname, '..')
const LOCALES_DIR = path.join(ROOT, 'locales')
const DESKTOP_SRC = path.join(ROOT, 'apps', 'desktop', 'src')

function flatten(obj, prefix = '', out = new Map()) {
  for (const [k, v] of Object.entries(obj)) {
    const key = prefix ? `${prefix}.${k}` : k
    if (v && typeof v === 'object' && !Array.isArray(v)) {
      flatten(v, key, out)
    } else {
      out.set(key, v)
    }
  }
  return out
}

function walk(dir, acc = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) walk(full, acc)
    else if (/\.(vue|ts|js)$/.test(entry.name)) acc.push(full)
  }
  return acc
}

const enPath = path.join(LOCALES_DIR, 'en.json')
const enFlat = flatten(JSON.parse(fs.readFileSync(enPath, 'utf8')))
const enKeys = new Set(enFlat.keys())
let failed = false

for (const file of fs.readdirSync(LOCALES_DIR).filter((f) => f.endsWith('.json')).sort()) {
  const flat = flatten(JSON.parse(fs.readFileSync(path.join(LOCALES_DIR, file), 'utf8')))
  const missing = [...enKeys].filter((k) => !flat.has(k))
  const extra = [...flat.keys()].filter((k) => !enKeys.has(k))
  if (missing.length || extra.length) {
    console.error(`[i18n] ${file}: missing=${missing.length} extra=${extra.length}`)
    failed = true
  } else {
    console.log(`[i18n] ${file}: OK (${flat.size} keys)`)
  }
}

const tCallRe = /\bt\(\s*['"]([a-zA-Z0-9_.-]+)['"]/g
const missingRefs = []
for (const file of walk(DESKTOP_SRC)) {
  const src = fs.readFileSync(file, 'utf8')
  let m
  while ((m = tCallRe.exec(src)) !== null) {
    const key = m[1]
    if (!enKeys.has(key)) {
      missingRefs.push(`${path.relative(ROOT, file)}: ${key}`)
    }
  }
}
if (missingRefs.length > 0) {
  console.error('[i18n] Missing static t(...) keys in en.json:')
  for (const r of [...new Set(missingRefs)]) console.error(`  - ${r}`)
  failed = true
} else {
  console.log('[i18n] All static Desktop t(...) keys exist in en.json.')
}

process.exit(failed ? 1 : 0)
