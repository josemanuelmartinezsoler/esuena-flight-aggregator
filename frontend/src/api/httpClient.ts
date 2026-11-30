export class ApiError extends Error {
  readonly httpStatus: number;

  constructor(httpStatus: number, message: string) {
    super(message);
    this.name = 'ApiError';
    this.httpStatus = httpStatus;
  }
}

export async function getJson<T>(path: string, abortSignal?: AbortSignal): Promise<T> {
  const response = await fetch(path, {
    method: 'GET',
    headers: { Accept: 'application/json' },
    signal: abortSignal,
  });
  return readJsonOrThrow<T>(response);
}

export async function postWithoutBody<T>(path: string): Promise<T> {
  const response = await fetch(path, {
    method: 'POST',
    headers: { Accept: 'application/json' },
  });
  return readJsonOrThrow<T>(response);
}

export function isAbortError(error: unknown): boolean {
  return error instanceof DOMException && error.name === 'AbortError';
}

async function readJsonOrThrow<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const problemMessage = await readProblemMessage(response);
    throw new ApiError(response.status, problemMessage);
  }
  return (await response.json()) as T;
}

async function readProblemMessage(response: Response): Promise<string> {
  const fallbackMessage = `HTTP ${response.status} ${response.statusText}`.trim();
  try {
    const problem = (await response.json()) as { detail?: unknown; title?: unknown };
    if (typeof problem.detail === 'string' && problem.detail !== '') {
      return problem.detail;
    }
    if (typeof problem.title === 'string' && problem.title !== '') {
      return problem.title;
    }
    return fallbackMessage;
  } catch {
    return fallbackMessage;
  }
}
