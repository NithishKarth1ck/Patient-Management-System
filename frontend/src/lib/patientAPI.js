export class ApiError extends Error {
  constructor(message, { status = null, code = null } = {}) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
  }
}

function getHttpErrorMessage(status, url) {
  if (status === 400)
    return "Please check the information you entered and try again.";
  if (status === 401 && /\/auth\/login(?:\?|$)/.test(url)) {
    return "Invalid email or password. Please try again.";
  }
  if (status === 401)
    return "Your session is invalid or has expired. Please sign in again.";
  if (status === 403)
    return "You don't have permission to perform this action.";
  if (status === 404) return "The requested information could not be found.";
  if (status === 409)
    return "This action conflicts with existing information. Please review your details and try again.";
  if (status === 413)
    return "The submitted information is too large. Please reduce it and try again.";
  if (status === 422)
    return "Some of the information you entered is invalid. Please review it and try again.";
  if (status >= 500)
    return "The server encountered a problem. Please try again in a moment.";
  return "We couldn't complete your request. Please try again.";
}

function getBackendMessage(payload) {
  if (!payload || typeof payload !== "object") return null;
  if (typeof payload.message === "string" && payload.message.trim())
    return payload.message.trim();
  if (typeof payload.detail === "string" && payload.detail.trim())
    return payload.detail.trim();

  if (Array.isArray(payload.errors)) {
    const messages = payload.errors
      .map((item) => {
        if (typeof item === "string") return item;
        if (!item || typeof item !== "object") return null;
        return item.defaultMessage || item.message || item.error;
      })
      .filter((message) => typeof message === "string" && message.trim());
    if (messages.length) return [...new Set(messages)].join(" ");
  }

  if (payload.errors && typeof payload.errors === "object") {
    const messages = Object.values(payload.errors).filter(
      (message) => typeof message === "string" && message.trim(),
    );
    if (messages.length) return [...new Set(messages)].join(" ");
  }

  const metadataFields = new Set([
    "timestamp",
    "status",
    "error",
    "path",
    "instance",
    "type",
    "title",
    "code",
  ]);
  const fieldMessages = Object.entries(payload)
    .filter(
      ([key, value]) =>
        !metadataFields.has(key) && typeof value === "string" && value.trim(),
    )
    .map(([, value]) => value.trim());
  if (fieldMessages.length) return [...new Set(fieldMessages)].join(" ");

  return null;
}

export async function apiRequest(url, options = {}) {
  const { method = "GET", headers = {}, body, signal, token } = options;
  const requestHeaders = { ...headers };

  if (token) requestHeaders.Authorization = `Bearer ${token}`;
  if (body !== undefined) requestHeaders["Content-Type"] = "application/json";

  let response;
  try {
    response = await fetch(url, {
      method,
      headers: requestHeaders,
      body: body !== undefined ? JSON.stringify(body) : undefined,
      signal,
    });
  } catch (error) {
    if (error?.name === "AbortError") throw error;
    throw new ApiError(
      "Unable to connect to the server. Check your internet connection and try again. If the problem continues, the service may be temporarily unavailable.",
      { code: "NETWORK_ERROR" },
    );
  }

  if (response.status === 204) return null;

  const contentType = response.headers.get("content-type") || "";
  let payload = null;
  if (contentType.includes("application/json")) {
    try {
      payload = await response.json();
    } catch {
      payload = null;
    }
  } else {
    try {
      const text = await response.text();
      if (text && !/^\s*</.test(text)) {
        try {
          payload = JSON.parse(text);
        } catch {
          payload = null;
        }
      }
    } catch {
      payload = null;
    }
  }

  if (!response.ok) {
    throw new ApiError(
      getBackendMessage(payload) || getHttpErrorMessage(response.status, url),
      {
        status: response.status,
        code: payload?.code || null,
      },
    );
  }

  if (payload === null) {
    throw new ApiError(
      "The server returned an unexpected response. Please try again.",
      {
        status: response.status,
        code: "INVALID_RESPONSE",
      },
    );
  }
  return payload;
}
