import type { PartnerRule, PurchaseRequest } from '@loyalty/shared';
import { fakeSession, mockApi } from '@loyalty/shared/testing';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from './App';
import { parseAmount, previewPoints } from './purchase';

const rule: PartnerRule = {
  partnerId: 'sky-airlines',
  name: 'Sky Airlines',
  pointsPerCurrencyUnit: 2,
  minimumAmount: 50,
  active: true,
};

const renderApp = () =>
  render(
    <App
      session={fakeSession({ roles: ['partner'] })}
      apiUrl="http://api.test"
      basePath="/parceiro"
    />,
  );

async function fillForm() {
  await userEvent.type(await screen.findByLabelText('Número do pedido'), 'order-1');
  await userEvent.type(screen.getByLabelText('Usuário do cliente'), 'ana');
  await userEvent.type(screen.getByLabelText('Valor da compra (R$)'), '1.500,00');
}

describe('Portal do Parceiro', () => {
  it('registra a compra, mostra os pontos e limpa o formulário', async () => {
    const received: unknown[] = [];
    mockApi({
      'GET /bff/partner/rule': { body: rule },
      'POST /bff/partner/purchases': ({ body }) => {
        received.push(body);
        return { status: 201, body: { ...(body as PurchaseRequest), id: 'p1', points: 3000 } };
      },
    });
    renderApp();
    await fillForm();
    expect(screen.getByText('3.000 pontos')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Registrar compra' }));

    expect(await screen.findByRole('status')).toHaveTextContent('ana recebe 3.000 pontos');
    expect(received).toEqual([
      { externalId: 'order-1', customerId: 'ana', amount: 1500, currency: 'BRL' },
    ]);
    expect(screen.getByLabelText('Número do pedido')).toHaveValue('');
  });

  it('aponta os campos inválidos sem chamar a API', async () => {
    const fetchMock = mockApi({ 'GET /bff/partner/rule': { body: rule } });
    renderApp();
    await userEvent.click(await screen.findByRole('button', { name: 'Registrar compra' }));

    expect(screen.getByLabelText('Valor da compra (R$)')).toHaveAccessibleDescription(
      'Informe um valor maior que zero, como 150,00.',
    );
    expect(screen.getByLabelText('Número do pedido')).toBeInvalid();
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('numa falha, mantém os dados para reenviar o mesmo pedido', async () => {
    mockApi({
      'GET /bff/partner/rule': { body: rule },
      'POST /bff/partner/purchases': { status: 503 },
    });
    renderApp();
    await fillForm();
    await userEvent.click(screen.getByRole('button', { name: 'Registrar compra' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('O serviço está fora do ar agora');
    expect(screen.getByLabelText('Número do pedido')).toHaveValue('order-1');
  });

  it('permite tentar de novo quando a regra não carrega', async () => {
    const replies = [{ status: 503 }, { body: rule }];
    mockApi({ 'GET /bff/partner/rule': () => replies.shift()! });
    renderApp();
    await userEvent.click(await screen.findByRole('button', { name: 'Tentar de novo' }));
    expect(await screen.findByRole('heading', { name: 'Sky Airlines' })).toBeInTheDocument();
  });
});

describe('parseAmount', () => {
  it.each([
    ['1.500,00', 1500],
    ['1500', 1500],
    ['1.500', 1500],
    ['19,9', 19.9],
    ['12.34', 12.34],
    ['0', null],
    ['-5', null],
    ['1,234.56', null],
    ['dez', null],
    ['', null],
  ])('%s -> %s', (input, expected) => {
    expect(parseAmount(input)).toBe(expected);
  });
});

describe('previewPoints', () => {
  it.each([
    [49.99, 0],
    [50, 100],
    [99.99, 199],
    [null, 0],
  ])('R$ %s -> %s pontos', (amount, expected) => {
    expect(previewPoints(rule, amount)).toBe(expected);
  });

  it('não perde ponto por erro de ponto flutuante', () => {
    expect(previewPoints({ ...rule, minimumAmount: 0, pointsPerCurrencyUnit: 100 }, 0.29)).toBe(29);
  });

  it('não gera pontos com a parceria pausada', () => {
    expect(previewPoints({ ...rule, active: false }, 100)).toBe(0);
  });
});
