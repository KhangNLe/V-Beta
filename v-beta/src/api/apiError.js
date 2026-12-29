const MAX_ERROR_LENGTH = 200;

/**
 * Extract user-facing text from a failed API response.
 *
 * Prefers the shared envelope `message`, then legacy `{ "error": "..." }`,
 * then plain text. An empty or unreadable body uses `fallback`. Displayed
 * text is capped at 200 characters.
 *
 * @param {Response} response
 * @param {string} fallback
 * @returns {Promise<string>}
 */
export async function readApiError(response, fallback) {
  const safeFallback = typeof fallback === "string" ? fallback : "";
  let text = "";
  try {
    text = await response.text();
  } catch {
    return safeFallback;
  }

  const trimmed = typeof text === "string" ? text.trim() : "";
  if (!trimmed) {
    return safeFallback;
  }

  return capErrorText(extractErrorText(trimmed) || trimmed);
}

/**
 * @param {string} trimmed
 * @returns {string}
 */
function extractErrorText(trimmed) {
  try {
    const parsed = JSON.parse(trimmed);
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
      return "";
    }
    if (typeof parsed.message === "string" && parsed.message.trim()) {
      return parsed.message.trim();
    }
    if (typeof parsed.error === "string" && parsed.error.trim()) {
      return parsed.error.trim();
    }
    return "";
  } catch {
    return "";
  }
}

/**
 * @param {string} value
 * @returns {string}
 */
function capErrorText(value) {
  return value.slice(0, MAX_ERROR_LENGTH);
}
