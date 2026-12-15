import { EmptyState, type Session } from '@loyalty/shared';
import { useAuth } from '@loyalty/shared/auth';
import { Link, Navigate, NavLink, Route, Routes } from 'react-router';
import { areasFor, AREAS, type Area } from './areas';
import { RemoteApp } from './RemoteApp';
import { SignInPage } from './SignInPage';
import styles from './Shell.module.css';

export function Shell({ apiUrl }: { apiUrl: string }) {
  const { session, signIn, signOut } = useAuth();
  if (!session) {
    return <SignInPage onSignIn={() => void signIn()} />;
  }
  const areas = areasFor(session.roles);

  return (
    <>
      <header className={styles.header}>
        <div className={styles.bar}>
          <Link to="/" className={styles.brand}>
            Loyalty Hub
          </Link>
          <nav aria-label="Áreas do portal" className={styles.nav}>
            {areas.map((area) => (
              <NavLink key={area.path} to={area.path}>
                {area.title}
              </NavLink>
            ))}
          </nav>
          <span className={styles.user}>{session.displayName}</span>
          <button type="button" className={styles.signOut} onClick={() => void signOut()}>
            Sair
          </button>
        </div>
      </header>
      <main className="lh-page">
        <Routes>
          <Route index element={areas[0] ? <Navigate to={areas[0].path} replace /> : <NoArea />} />
          {AREAS.map((area) => (
            <Route
              key={area.path}
              path={`${area.path}/*`}
              element={<AreaRoute area={area} session={session} apiUrl={apiUrl} />}
            />
          ))}
          <Route path="*" element={<NotFound />} />
        </Routes>
      </main>
    </>
  );
}

function AreaRoute({ area, session, apiUrl }: { area: Area; session: Session; apiUrl: string }) {
  if (!session.roles.includes(area.role)) {
    return (
      <EmptyState title={`Seu perfil não tem acesso a ${area.title}`}>
        <Link to="/">Voltar ao início</Link>
      </EmptyState>
    );
  }
  return (
    <RemoteApp
      key={area.remote}
      name={area.remote}
      title={area.title}
      session={session}
      apiUrl={apiUrl}
      basePath={area.path}
    />
  );
}

function NoArea() {
  return (
    <EmptyState title="Seu perfil ainda não tem uma área no portal">
      <p>O portal atende clientes e parceiros. A operação usa as APIs administrativas.</p>
    </EmptyState>
  );
}

function NotFound() {
  return (
    <EmptyState title="Esta página não existe">
      <Link to="/">Voltar ao início</Link>
    </EmptyState>
  );
}
