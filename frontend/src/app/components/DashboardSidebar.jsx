"use client";

export default function DashboardSidebar({
  sections,
  activeSection,
  onNavigate,
  onLogout,
}) {
  return (
    <aside className="sidebar">
      <div className="brand">
        <span className="brand-mark">+</span>
        <div>
          <strong>CarePoint</strong>
          <small>Patient management</small>
        </div>
      </div>
      <p className="sidebar-caption">WORKSPACE</p>
      <nav className="sidebar-nav" aria-label="Management sections">
        {sections.map((section) => (
          <button
            key={section.id}
            type="button"
            className={
              activeSection === section.id ? "nav-item active" : "nav-item"
            }
            onClick={() => onNavigate(section.id)}
          >
            <span className="nav-icon" aria-hidden="true">
              {section.icon}
            </span>
            <span>{section.label}</span>
          </button>
        ))}
      </nav>
      <div className="sidebar-bottom">
        <div className="profile-mini">
          <span className="avatar">U</span>
          <div>
            <strong>Workspace</strong>
            <small>Administrator</small>
          </div>
        </div>
        <button className="logout-button" onClick={onLogout}>
          Sign out
        </button>
      </div>
    </aside>
  );
}
