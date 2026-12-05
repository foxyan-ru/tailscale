export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    message: string,
    public readonly headers?: Record<string, string>,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

export class UpstreamError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    message: string,
    public readonly retryAfter?: string,
  ) {
    super(message);
    this.name = "UpstreamError";
  }
}

export function upstreamErrorFromResponse(status: number, body: string, retryAfter: string | null): UpstreamError {
  let message = `Upstream HTTP ${status}`;
  try {
    const parsed = JSON.parse(body) as {
      error?: string;
      message?: string;
      status?: { error_message?: string };
    };
    message = parsed.status?.error_message ?? parsed.error ?? parsed.message ?? message;
  } catch {
    if (body.trim()) message = body.trim().slice(0, 200);
  }

  const code =
    status === 404
      ? "upstream_not_found"
      : status === 429
        ? "upstream_rate_limited"
        : status === 401 || status === 403
          ? "upstream_auth"
          : "upstream_error";

  return new UpstreamError(status, code, message, retryAfter ?? undefined);
}
