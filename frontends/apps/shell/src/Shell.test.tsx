import type { Role } from '@loyalty/shared';
import { useAuth } from '@loyalty/shared/auth';
import { fakeSession } from '@loyalty/shared/testing';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { loadRemoteApp } from './remotes';
import { Shell } from './Shell';

jest.mock('@loyalty/shared/auth', () => ({ useAuth: jest.fn() }));
jest.mock('./remotes', () => ({ loadRemoteApp: jest.fn() }));

const signIn = jest.fn(() => Promise.resolve());
const signOut = jest.fn(() => Promise.resolve());

function renderShell(roles: Role[] | null, path = '/') {
  jest
    .mocked(useAuth)
    .mockReturnValue({ session: roles && fakeSession({ roles }), signIn, signOut });
  render(
    <MemoryRouter initialEntries={[path]}>
      <Shell apiUrl="http://api.test" />
    </MemoryRouter>,
  );
}

describe('Shell', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    jest.spyOn(console, 'error').mockImplementation(() => undefined);
    jest.mocked(loadRemoteApp).mockImplementation((name) =>
      Promise.resolve({
        default: ({ basePath }) => (
          <p>
            remoto {name} em {basePath}
          </p>
        ),
      }),
    );
  });

  it('pede login a quem não tem sessão', async () => {
    renderShell(null);
    await userEvent.click(screen.getByRole('button', { name: 'Entrar' }));
    expect(signIn).toHaveBeenCalled();
    expect(loadRemoteApp).not.toHaveBeenCalled();
  });

  it.each<[Role, string, string]>([
    ['customer', 'Minha Conta', 'remoto account em /conta'],
    ['partner', 'Portal do Parceiro', 'remoto partner em /parceiro'],
  ])('leva %s direto para %s', async (role, title, content) => {
    renderShell([role]);
    expect(await screen.findByText(content)).toBeInTheDocument();
    expect(screen.getByRole('navigation')).toHaveTextContent(title);
  });

  it('não carrega o micro-frontend de um papel que o usuário não tem', () => {
    renderShell(['customer'], '/parceiro');
    expect(screen.getByText('Seu perfil não tem acesso a Portal do Parceiro')).toBeInTheDocument();
    expect(loadRemoteApp).not.toHaveBeenCalled();
  });

  it('explica ao admin que o portal não tem área para ele', () => {
    renderShell(['admin']);
    expect(screen.getByText('Seu perfil ainda não tem uma área no portal')).toBeInTheDocument();
  });

  it('mantém o portal no ar quando um remoto falha, e permite tentar de novo', async () => {
    jest.mocked(loadRemoteApp).mockRejectedValueOnce(new Error('fora do ar'));
    renderShell(['customer', 'partner']);

    expect(await screen.findByRole('alert')).toHaveTextContent('Minha Conta está fora do ar');
    expect(screen.getByRole('link', { name: 'Portal do Parceiro' })).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }));
    expect(await screen.findByText('remoto account em /conta')).toBeInTheDocument();
    expect(loadRemoteApp).toHaveBeenLastCalledWith('account', 1);
  });

  it('contém um remoto que quebra ao renderizar', async () => {
    jest.mocked(loadRemoteApp).mockResolvedValue({
      default: () => {
        throw new Error('bug no remoto');
      },
    });
    renderShell(['customer']);
    expect(await screen.findByRole('alert')).toHaveTextContent('Minha Conta está fora do ar');
    expect(screen.getByRole('button', { name: 'Sair' })).toBeInTheDocument();
  });
});
