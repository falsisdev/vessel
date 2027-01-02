/**
 * Parses JSON safely without ever throwing a SyntaxError on corrupted local storage
 * or schema-drifted persisted settings.
 */
export function safeJsonParse<T>(raw: string | null | undefined, fallback: T): T {
  if (typeof raw !== 'string' || raw.trim().length === 0) {
    return fallback
  }
  try {
    const parsed = JSON.parse(raw) as T | null | undefined
    return parsed === null || parsed === undefined ? fallback : parsed
  } catch {
    return fallback
  }
}
