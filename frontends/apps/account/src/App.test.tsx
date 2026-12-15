import type { Catalog, Dashboard, Redemption } from '@loyalty/shared';
import { fakeSession, mockApi } from '@loyalty/shared/testing';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router';
import App from './App';

const redemption: Redemption = {
  id: 'r1',
  rewardId: 'coffee',
  rewardName: 'Café especial',
  points: 150,
  status: 'PENDING',
  rejectionReason: null,
  createdAt: '2026-12-15T12:00:00Z',
};

const dashboard: Dashboard = {
  customerId: 'ana',
  balance: { points: 3000, expiringIn30Days: 200, nextExpiration: '2027-01-10T12:00:00Z' },
  recentActivity: [
    {
      id: 'e1',
      type: 'CREDIT',
      points: 3000,
      remainingPoints: 2850,
      expiresAt: '2027-12-15T12:00:00Z',
      createdAt: '2026-12-15T12:00:00Z',
    },
  ],
  recentRedemptions: [{ ...redemption, status: 'CONFIRMED' }],
  notifications: [],
  degraded: [],
};

const reward = { sku: 's', description: null, stock: 5, available: true };
const catalog: Catalog = {
  balance: 3000,
  items: [
    {
      ...reward,
      id: 'coffee',
      name: 'Café especial',
      pointsCost: 150,
      affordable: true,
      missingPoints: 0,
    },
    {
      ...reward,
      id: 'trip',
      name: 'Passagem',
      pointsCost: 25000,
      affordable: false,
      missingPoints: 22000,
    },
    {
      ...reward,
      id: 'tv',
      name: 'TV',
      pointsCost: 10,
      affordable: true,
      missingPoints: 0,
      available: false,
    },
  ],
};

function renderApp(path = '/conta') {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route
          path="/conta/*"
          element={<App session={fakeSession()} apiUrl="http://api.test" basePath="/conta" />}
        />
      </Routes>
    </MemoryRouter>,
  );
}

describe('Minha Conta', () => {
  it('mostra saldo, vencimento, extrato e resgates', async () => {
    mockApi({ 'GET /bff/me/dashboard': { body: dashboard } });
    renderApp();

    const balance = await screen.findByRole('region', { name: 'Saldo de pontos' });
    expect(balance).toHaveTextContent('3.000 pontos');
    expect(balance).toHaveTextContent('200 pontos vencem em 30 dias');
    expect(screen.getByRole('region', { name: 'Extrato' })).toHaveTextContent('+3.000');
    expect(screen.getByRole('region', { name: 'Últimos resgates' })).toHaveTextContent(
      'Confirmado',
    );
    expect(screen.getByText('Nenhum aviso por enquanto')).toBeInTheDocument();
  });

  it('com um serviço fora, avisa só naquela parte e mantém o resto da tela', async () => {
    mockApi({
      'GET /bff/me/dashboard': {
        body: { ...dashboard, balance: null, notifications: null, degraded: ['balance'] },
      },
    });
    renderApp();

    expect(await screen.findByText(/Seu saldo está indisponível agora/)).toBeInTheDocument();
    expect(screen.getByRole('region', { name: 'Avisos' })).toHaveTextContent(
      'Não conseguimos carregar esta parte agora.',
    );
    expect(screen.getByRole('region', { name: 'Extrato' })).toHaveTextContent('+3.000');
  });

  it('mostra o código de suporte quando a tela inteira falha', async () => {
    mockApi({ 'GET /bff/me/dashboard': { status: 403 } });
    renderApp();
    expect(await screen.findByRole('alert')).toHaveTextContent(/Código para o suporte: [0-9a-f-]+/);
  });

  it('só libera o resgate do que cabe no saldo e tem estoque', async () => {
    mockApi({ 'GET /bff/catalog': { body: catalog } });
    renderApp('/conta/recompensas');

    expect(await screen.findByRole('button', { name: 'Resgatar: Café especial' })).toBeEnabled();
    expect(screen.getByRole('button', { name: 'Faltam 22.000: Passagem' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Esgotado: TV' })).toBeDisabled();
  });

  async function redeemCoffee(outcome: Redemption) {
    const states = [redemption, outcome];
    const fetchMock = mockApi({
      'GET /bff/catalog': { body: catalog },
      'POST /bff/redemptions': { status: 202, body: redemption },
      'GET /bff/redemptions/r1': () => ({ body: states.length > 1 ? states.shift() : states[0] }),
    });
    renderApp('/conta/recompensas');
    await userEvent.click(await screen.findByRole('button', { name: 'Resgatar: Café especial' }));
    const dialog = screen.getByRole('dialog', { name: 'Resgatar Café especial?' });
    expect(dialog).toHaveTextContent('Seu saldo fica em 2.850.');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Resgatar' }));
    expect(await screen.findByText(/Estamos confirmando o resgate/)).toBeInTheDocument();
    return fetchMock;
  }

  it('acompanha o resgate de PENDING até CONFIRMED e atualiza o saldo', async () => {
    const fetchMock = await redeemCoffee({ ...redemption, status: 'CONFIRMED' });

    expect(
      await screen.findByText(/Resgate confirmado: Café especial/, {}, { timeout: 4000 }),
    ).toBeInTheDocument();
    await waitFor(() => {
      const catalogCalls = fetchMock.mock.calls.filter(([url]) => String(url).endsWith('/catalog'));
      expect(catalogCalls).toHaveLength(2);
    });
  });

  it('explica a recusa e garante que nada foi descontado', async () => {
    await redeemCoffee({
      ...redemption,
      status: 'REJECTED',
      rejectionReason: 'INSUFFICIENT_BALANCE',
    });
    expect(await screen.findByRole('alert', {}, { timeout: 4000 })).toHaveTextContent(
      'Seu saldo não cobria este resgate. Nenhum ponto foi descontado.',
    );
  });

  it('cancelar a confirmação não envia nada', async () => {
    const fetchMock = mockApi({ 'GET /bff/catalog': { body: catalog } });
    renderApp('/conta/recompensas');
    await userEvent.click(await screen.findByRole('button', { name: 'Resgatar: Café especial' }));
    await userEvent.click(screen.getByRole('button', { name: 'Cancelar' }));

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('lista os resgates e convida quem ainda não fez nenhum', async () => {
    mockApi({ 'GET /bff/redemptions': { body: { content: [] } } });
    renderApp('/conta/resgates');
    expect(await screen.findByText('Você ainda não fez resgates')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Ver recompensas' })).toHaveAttribute(
      'href',
      '/conta/recompensas',
    );
  });
});
