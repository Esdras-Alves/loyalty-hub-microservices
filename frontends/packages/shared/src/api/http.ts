import type { Session } from '../contract';

interface ProblemBody {
  title?: string;
  detail?: string;
  code?: string;
  message?: string | string[];
}

/** Erro de API com o correlation id, que o suporte usa para achar a requisição nos logs. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
    readonly correlationId: string,
    readonly code?: string,
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

export interface ApiClient {
  get: <T>(path: string) => Promise<T>;
  post: <T>(path: string, body: unknown) => Promise<T>;
}

const FALLBACK_MESSAGES: Record<number, string> = {
  401: 'Sua sessão expirou. Entre novamente.',
  403: 'Você não tem acesso a esta informação.',
  404: 'Não encontramos o que você procura.',
  503: 'O serviço está fora do ar agora. Tente de novo em instantes.',
};

export function createApiClient(apiUrl: string, session: Session): ApiClient {
  async function send<T>(method: string, path: string, body?: unknown): Promise<T> {
    const correlationId = crypto.randomUUID();
    const attempt = async (forceRefresh: boolean): Promise<Response> => {
      const token = await session.getAccessToken({ forceRefresh });
      return fetch(`${apiUrl}${path}`, {
        method,
        headers: {
          Accept: 'application/json',
          Authorization: `Bearer ${token}`,
          'X-Correlation-Id': correlationId,
          ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
        },
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    };

    let response: Response;
    try {
      response = await attempt(false);
      if (response.status === 401) {
        // O token pode ter sido revogado antes de expirar: renova e tenta uma única vez.
        response = await attempt(true);
      }
    } catch (error) {
      if (error instanceof ApiError) {
        throw error;
      }
      throw new ApiError(
        0,
        'Não conseguimos falar com o servidor. Verifique sua conexão.',
        correlationId,
      );
    }

    if (response.status === 401) {
      session.expire();
    }
    if (!response.ok) {
      throw await toApiError(response, correlationId);
    }
    return (await response.json()) as T;
  }

  return {
    get: (path) => send('GET', path),
    post: (path, body) => send('POST', path, body),
  };
}

async function toApiError(response: Response, correlationId: string): Promise<ApiError> {
  const problem = (await response.json().catch(() => ({}))) as ProblemBody;
  const validation = Array.isArray(problem.message) ? problem.message.join('. ') : problem.message;
  const message =
    problem.detail ??
    FALLBACK_MESSAGES[response.status] ??
    validation ??
    problem.title ??
    'Algo deu errado. Tente novamente.';
  return new ApiError(response.status, message, correlationId, problem.code);
}
