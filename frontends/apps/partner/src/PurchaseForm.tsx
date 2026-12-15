import {
  ErrorNotice,
  formatPoints,
  type ApiClient,
  type PartnerRule,
  type Purchase,
} from '@loyalty/shared';
import { useId, useState, type FormEvent, type InputHTMLAttributes } from 'react';
import {
  parseAmount,
  previewPoints,
  validate,
  type PurchaseErrors,
  type PurchaseFields,
} from './purchase';
import styles from './PurchaseForm.module.css';

const EMPTY: PurchaseFields = { externalId: '', customerId: '', amount: '' };

interface PurchaseFormProps {
  api: ApiClient;
  rule: PartnerRule;
  onRegistered: (purchase: Purchase) => void;
}

export function PurchaseForm({ api, rule, onRegistered }: PurchaseFormProps) {
  const [fields, setFields] = useState(EMPTY);
  const [errors, setErrors] = useState<PurchaseErrors>({});
  const [failure, setFailure] = useState<unknown>(null);
  const [registered, setRegistered] = useState<Purchase | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const change = (name: keyof PurchaseFields) => (value: string) => {
    setFields((current) => ({ ...current, [name]: value }));
    setErrors((current) => ({ ...current, [name]: undefined }));
  };

  const submit = async () => {
    const result = validate(fields);
    setRegistered(null);
    setFailure(null);
    if ('errors' in result) {
      setErrors(result.errors);
      return;
    }
    setSubmitting(true);
    try {
      const purchase = await api.post<Purchase>('/bff/partner/purchases', result.request);
      setRegistered(purchase);
      onRegistered(purchase);
      setFields(EMPTY);
    } catch (error) {
      // Os campos ficam como estão: reenviar o mesmo pedido é seguro, a API é idempotente.
      setFailure(error);
    } finally {
      setSubmitting(false);
    }
  };

  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    void submit();
  };
  const points = previewPoints(rule, parseAmount(fields.amount));

  return (
    <form className={styles.form} onSubmit={onSubmit} noValidate>
      <Field
        label="Número do pedido"
        hint="O mesmo número nunca gera pontos duas vezes."
        value={fields.externalId}
        error={errors.externalId}
        onValue={change('externalId')}
        maxLength={64}
        autoComplete="off"
      />
      <Field
        label="Usuário do cliente"
        value={fields.customerId}
        error={errors.customerId}
        onValue={change('customerId')}
        maxLength={64}
        autoComplete="off"
        autoCapitalize="none"
      />
      <Field
        label="Valor da compra (R$)"
        value={fields.amount}
        error={errors.amount}
        onValue={change('amount')}
        inputMode="decimal"
        autoComplete="off"
      />
      <p className={styles.preview} aria-live="polite">
        O cliente recebe <strong>{formatPoints(points)} pontos</strong>
      </p>
      <button type="submit" className="lh-button" disabled={submitting}>
        {submitting ? 'Registrando…' : 'Registrar compra'}
      </button>
      {failure !== null && <ErrorNotice error={failure} />}
      {registered && (
        <div className="lh-notice lh-notice--ok" role="status">
          <p>
            {`Compra registrada: ${registered.customerId} recebe ${formatPoints(registered.points)} pontos.`}
          </p>
        </div>
      )}
    </form>
  );
}

interface FieldProps extends InputHTMLAttributes<HTMLInputElement> {
  label: string;
  hint?: string;
  error?: string;
  onValue: (value: string) => void;
}

function Field({ label, hint, error, onValue, ...input }: FieldProps) {
  const id = useId();
  const message = error ?? hint;
  return (
    <div className={styles.field}>
      <label htmlFor={id}>{label}</label>
      <input
        {...input}
        id={id}
        aria-invalid={error !== undefined}
        aria-describedby={message ? `${id}-message` : undefined}
        onChange={(event) => onValue(event.target.value)}
      />
      {message && (
        <p id={`${id}-message`} className={error ? styles.error : 'lh-muted'}>
          {message}
        </p>
      )}
    </div>
  );
}
