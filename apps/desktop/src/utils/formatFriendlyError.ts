export interface FriendlyErrorResult {
  message: string
  details?: string
}

/**
 * Translates raw Rust/QuickJS/network error strings into concise, human-friendly messages
 * while preserving the original technical text in `details` for clipboard copying.
 */
export function formatFriendlyError(raw: unknown, lang = 'en'): FriendlyErrorResult {
  const details = typeof raw === 'string' ? raw.trim() : raw instanceof Error ? raw.message : String(raw ?? '').trim()
  if (!details) {
    return {
      message: lang === 'tr' ? 'Beklenmeyen bir hata oluştu.' : 'An unexpected error occurred.',
    }
  }

  const lower = details.toLowerCase()
  const isTr = lang.startsWith('tr')

  // Already looks like a clean short user-facing sentence without technical error markers
  const looksTechnical =
    details.includes('[Vessel') ||
    /http\s*[45]\d\d|status\s*[45]\d\d|err_|econn|etimedout|enotfound|tls|ssl|cert|json|panic|syntaxerror|typeerror|failed to fetch|networkerror/i.test(
      details,
    ) ||
    details.length > 140

  if (!looksTechnical) {
    return { message: details }
  }

  if (lower.includes('domainblocked') || lower.includes('domain blocked')) {
    return {
      message: isTr
        ? 'Bu kaynak yeni bir alan adına erişim izni bekliyor.'
        : 'This source is waiting for domain permission.',
      details,
    }
  }
  if (lower.includes('timeout') || lower.includes('etimedout') || lower.includes('timed out')) {
    return {
      message: isTr
        ? 'Kaynak zaman aşımına uğradı. Lütfen tekrar deneyin veya başka bir kaynak seçin.'
        : 'The source timed out. Please retry or choose another source.',
      details,
    }
  }
  if (lower.includes('401') || lower.includes('unauthorized') || lower.includes('invalid token')) {
    return {
      message: isTr
        ? 'Oturum süresi doldu veya giriş gerekiyor. Hesabınızı yeniden bağlayın.'
        : 'Authentication required or session expired. Please reconnect your account.',
      details,
    }
  }
  if (lower.includes('403') || lower.includes('forbidden') || lower.includes('cloudflare')) {
    return {
      message: isTr
        ? 'Site erişimi engelledi (403/koruma). Farklı bir kaynak veya ayna adresi deneyin.'
        : 'Access was blocked by the remote site (403). Try another source or mirror.',
      details,
    }
  }
  if (lower.includes('404') || lower.includes('not found')) {
    return {
      message: isTr
        ? 'İstenen içerik veya adres bulunamadı (404).'
        : 'The requested content or endpoint could not be found (404).',
      details,
    }
  }
  if (lower.includes('429') || lower.includes('rate limit') || lower.includes('too many requests')) {
    return {
      message: isTr
        ? 'Çok fazla istek gönderildi. Birkaç saniye bekleyip tekrar deneyin.'
        : 'Too many requests were sent. Wait a moment and try again.',
      details,
    }
  }
  if (lower.includes('tls') || lower.includes('ssl') || lower.includes('certificate')) {
    return {
      message: isTr
        ? 'Güvenli bağlantı (SSL/TLS) sertifikası doğrulanamadı.'
        : 'Could not verify the secure (SSL/TLS) certificate.',
      details,
    }
  }
  if (lower.includes('enospc') || lower.includes('no space') || lower.includes('disk full')) {
    return {
      message: isTr
        ? 'Yeterli disk alanı yok. Yer açıp tekrar deneyin.'
        : 'Not enough free disk space. Free up space and try again.',
      details,
    }
  }
  if (
    lower.includes('econn') ||
    lower.includes('enotfound') ||
    lower.includes('failed to fetch') ||
    lower.includes('networkerror') ||
    lower.includes('vesselnetworkerror')
  ) {
    return {
      message: isTr
        ? 'Bağlantı kurulamadı. İnternetinizi kontrol edip tekrar deneyin.'
        : 'Could not connect to the source. Check your connection and try again.',
      details,
    }
  }
  if (lower.includes('ssrf') || lower.includes('vesselsecurityerror')) {
    return {
      message: isTr
        ? 'Güvenlik nedeniyle bu adrese bağlantı engellendi.'
        : 'Connection to this address was blocked for security reasons.',
      details,
    }
  }

  return {
    message: isTr
      ? 'İşlem tamamlanamadı. Teknik detayı kopyalayabilirsiniz.'
      : 'The operation could not be completed. You can copy the technical details.',
    details,
  }
}
