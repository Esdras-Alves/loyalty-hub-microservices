import {
  ApiError,
  type ApiClient,
  type Catalog,
  type Dashboard,
  type Page,
  type Redemption,
} from '@loyalty/shared';
import { QueryClient, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { createContext, useContext } from 'react';

const PENDING_POLL_MS = 1500;

export const ApiContext = createContext<ApiClient | null>(null);

function useApi(): ApiClient {
  const api = useContext(ApiContext);
  if (!api) {
    throw new Error('ApiContext não configurado');
  }
  return api;
}

export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: 10_000,
        // Erros 4xx não melhoram sozinhos: só vale repetir falha de rede ou do servidor.
        retry: (failures, error) =>
          failures < 2 && !(error instanceof ApiError && error.status >= 400 && error.status < 500),
      },
    },
  });
}

const hasPending = (redemptions?: Redemption[] | null): boolean =>
  redemptions?.some((redemption) => redemption.status === 'PENDING') ?? false;

export function useDashboard() {
  const api = useApi();
  return useQuery({
    queryKey: ['dashboard'],
    queryFn: () => api.get<Dashboard>('/bff/me/dashboard'),
    refetchInterval: ({ state }) =>
      hasPending(state.data?.recentRedemptions) ? PENDING_POLL_MS : false,
  });
}

export function useCatalog() {
  const api = useApi();
  return useQuery({ queryKey: ['catalog'], queryFn: () => api.get<Catalog>('/bff/catalog') });
}

export function useRedemptions() {
  const api = useApi();
  return useQuery({
    queryKey: ['redemptions'],
    queryFn: () => api.get<Page<Redemption>>('/bff/redemptions'),
    refetchInterval: ({ state }) => (hasPending(state.data?.content) ? PENDING_POLL_MS : false),
  });
}

/** Pede o resgate e acompanha o saga: a API responde PENDING e o resultado chega depois. */
export function useRedeem() {
  const api = useApi();
  const queryClient = useQueryClient();

  const request = useMutation({
    mutationFn: (rewardId: string) => api.post<Redemption>('/bff/redemptions', { rewardId }),
  });
  const requested = request.data;

  const tracking = useQuery({
    queryKey: ['redemption', requested?.id],
    enabled: requested !== undefined,
    queryFn: async () => {
      const redemption = await api.get<Redemption>(`/bff/redemptions/${requested?.id}`);
      if (redemption.status !== 'PENDING') {
        for (const key of ['dashboard', 'catalog', 'redemptions']) {
          void queryClient.invalidateQueries({ queryKey: [key] });
        }
      }
      return redemption;
    },
    refetchInterval: ({ state }) =>
      state.data === undefined || state.data.status === 'PENDING' ? PENDING_POLL_MS : false,
  });

  return {
    redeem: request.mutate,
    reset: request.reset,
    isRequesting: request.isPending,
    error: request.error,
    redemption: requested && (tracking.data ?? requested),
  };
}
