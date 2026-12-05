export default function ModulePlaceholderCard({ title, description, scheduledPhase }) {
  return (
    <div className="card">
      <div className="card-header">
        <h2 className="card-title">{title}</h2>
        <span className="badge badge-info">{scheduledPhase}</span>
      </div>
      <p style={{ margin: 0, color: 'var(--ua-text-muted)' }}>{description}</p>
    </div>
  );
}
