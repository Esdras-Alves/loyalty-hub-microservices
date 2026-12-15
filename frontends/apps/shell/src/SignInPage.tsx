import styles from './SignInPage.module.css';

export function SignInPage({ onSignIn }: { onSignIn: () => void }) {
  return (
    <main className={styles.page}>
      <div className={styles.ticket}>
        <div className={styles.body}>
          <p className={styles.brand}>Loyalty Hub</p>
          <h1>Suas compras viram pontos. Seus pontos viram recompensas.</h1>
          <p>Veja seu saldo, acompanhe o que está para vencer e resgate quando quiser.</p>
        </div>
        <div className={styles.stub}>
          <button type="button" className="lh-button" onClick={onSignIn}>
            Entrar
          </button>
          <p className="lh-muted">Clientes e parceiros usam o mesmo acesso.</p>
        </div>
      </div>
    </main>
  );
}
