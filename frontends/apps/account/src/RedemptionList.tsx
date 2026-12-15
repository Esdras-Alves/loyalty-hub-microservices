import { formatDateTime, formatPoints, type Redemption } from '@loyalty/shared';
import { rejectionLabel, STATUS_LABELS } from './labels';
import styles from './lists.module.css';

export function RedemptionList({ redemptions }: { redemptions: Redemption[] }) {
  return (
    <ul className={styles.list}>
      {redemptions.map((redemption) => (
        <li key={redemption.id}>
          <div>
            <p className={styles.title}>{redemption.rewardName}</p>
            <p className="lh-muted">{formatDateTime(redemption.createdAt)}</p>
            {redemption.status === 'REJECTED' && (
              <p className="lh-muted">{rejectionLabel(redemption.rejectionReason)}</p>
            )}
          </div>
          <div className={styles.amount}>
            <p>{formatPoints(redemption.points)} pontos</p>
            <p className={styles.status} data-status={redemption.status}>
              {STATUS_LABELS[redemption.status]}
            </p>
          </div>
        </li>
      ))}
    </ul>
  );
}
