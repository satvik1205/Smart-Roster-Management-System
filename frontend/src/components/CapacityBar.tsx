export function CapacityBar({
  scheduled,
  required,
  showLabel = true,
}: {
  scheduled: number;
  required: number;
  showLabel?: boolean;
}) {
  const percent = required <= 0 ? 100 : Math.min(100, Math.round((scheduled * 1000) / required) / 10);
  const tone =
    required <= 0 || scheduled >= required
      ? 'bg-teal'
      : scheduled === 0
        ? 'bg-rust'
        : 'bg-amber';

  return (
    <div>
      <div
        className="h-1.5 w-full overflow-hidden border border-line/70 bg-paper-deep"
        role="img"
        aria-label={`${scheduled} of ${required} slots filled`}
      >
        <div className={`h-full ${tone}`} style={{ width: `${percent}%` }} />
      </div>
      {showLabel && (
        <div className="mt-1 flex items-center justify-between font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
          <span>
            {scheduled} / {required}
          </span>
          <span className={scheduled >= required ? 'text-teal-deep' : 'text-ink-muted'}>
            {required <= 0 ? 'No minimum' : `${percent}%`}
          </span>
        </div>
      )}
    </div>
  );
}
