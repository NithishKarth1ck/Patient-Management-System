"use client";

import { useCallback, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { apiRequest } from "@/lib/patientAPI";
import PatientRegistration from "@/app/components/PatientRegistration";

const sections = [
  { id: "patients", label: "Patients", icon: "P" },
  { id: "doctors", label: "Doctors", icon: "D" },
  { id: "appointments", label: "Appointments", icon: "A" }
];

export default function Home() {
  const router = useRouter();
  const [activeSection, setActiveSection] = useState("patients");
  const [patients, setPatients] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [searchTerm, setSearchTerm] = useState("");
  const [selectedPatient, setSelectedPatient] = useState(null);
  const [patientFormOpen, setPatientFormOpen] = useState(false);

  const normalizedSearch = searchTerm.trim().toLowerCase();
  const filteredPatients = patients.filter((patient) =>
    (`${patient.firstName || ""} ${patient.lastName || ""}`).toLowerCase().includes(normalizedSearch) ||
    (patient.email || "").toLowerCase().includes(normalizedSearch)
  );

  const fetchPatients = useCallback(async (signal, showLoading = true) => {
    const token = sessionStorage.getItem("token");
    if (!token) {
      router.replace("/login");
      return;
    }
    if (showLoading) setLoading(true);
    setError("");

    try {
      const data = await apiRequest(
        `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/patients`,
        { method: "GET", token, signal }
      );
      if (!Array.isArray(data)) throw new Error("Unexpected patient data received.");
      setPatients(data);
    } catch (err) {
      if (err.name !== "AbortError") setError(err.message || "Failed to fetch patients.");
    } finally {
      if (showLoading && !signal?.aborted) setLoading(false);
    }
  }, [router]);

  useEffect(() => {
    const controller = new AbortController();
    fetchPatients(controller.signal);
    return () => controller.abort();
  }, [fetchPatients]);

  function handlePatientSaved() {
    setSelectedPatient(null);
    setPatientFormOpen(false);
    fetchPatients(undefined, false);
  }

  function handleEdit(patient) {
    setSelectedPatient(patient);
    setPatientFormOpen(true);
  }

  async function handleDelete(patient) {
    if (!window.confirm(`Are you sure you want to delete ${patient.firstName || ""} ${patient.lastName || ""}?`)) return;
    const token = sessionStorage.getItem("token");
    if (!token) {
      router.replace("/login");
      return;
    }
    setError("");
    try {
      await apiRequest(
        `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/patients/${patient.id}`,
        { method: "DELETE", token }
      );
      if (selectedPatient?.id === patient.id) {
        setSelectedPatient(null);
        setPatientFormOpen(false);
      }
      await fetchPatients(undefined, false);
    } catch (err) {
      setError(err.message || "Unable to delete patient.");
    }
  }

  function openNewPatientForm() {
    setSelectedPatient(null);
    setPatientFormOpen(true);
  }

  function closePatientForm() {
    setSelectedPatient(null);
    setPatientFormOpen(false);
  }

  function handleLogout() {
    sessionStorage.removeItem("token");
    router.replace("/login");
  }

  if (loading) return <div className="app-loading">Loading your dashboard…</div>;

  const activeLabel = sections.find((item) => item.id === activeSection)?.label;

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark">+</span>
          <div><strong>CarePoint</strong><small>Patient management</small></div>
        </div>

        <p className="sidebar-caption">WORKSPACE</p>
        <nav className="sidebar-nav" aria-label="Management sections">
          {sections.map((section) => (
            <button
              key={section.id}
              type="button"
              className={activeSection === section.id ? "nav-item active" : "nav-item"}
              onClick={() => {
                setActiveSection(section.id);
                setPatientFormOpen(false);
                setSelectedPatient(null);
                setError("");
              }}
            >
              <span className="nav-icon" aria-hidden="true">{section.icon}</span>
              <span>{section.label}</span>
              {section.id === "patients" && <span className="nav-count">{patients.length}</span>}
            </button>
          ))}
        </nav>

        <div className="sidebar-bottom">
          <div className="profile-mini"><span className="avatar">U</span><div><strong>Workspace</strong><small>Administrator</small></div></div>
          <button className="logout-button" onClick={handleLogout}>Sign out</button>
        </div>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <span className="breadcrumb">Workspace <span>/</span> {activeLabel}</span>
          <span className="status-pill"><span /> Local environment</span>
        </header>

        <div className="content-area">
          {activeSection === "patients" ? (
            <>
              <div className="page-heading">
                <div><p className="eyebrow">DIRECTORY</p><h1>Patients</h1><p className="page-subtitle">Manage patient records and personal information.</p></div>
                {!patientFormOpen && <button className="primary-button" onClick={openNewPatientForm}><span>＋</span> Add patient</button>}
              </div>

              {error && <p className="alert-error" role="alert">{error}</p>}

              {patientFormOpen ? (
                <section className="surface form-surface">
                  <div className="surface-heading"><div><h2>{selectedPatient ? "Edit patient" : "Add a patient"}</h2><p>{selectedPatient ? "Update the details below." : "Enter the details to create a patient record."}</p></div><button className="text-button" type="button" onClick={closePatientForm}>Cancel</button></div>
                  <PatientRegistration selectedPatient={selectedPatient} onPatientSaved={handlePatientSaved} onCancelEdit={closePatientForm} />
                </section>
              ) : (
                <section className="surface">
                  <div className="list-toolbar"><div><h2>Patient records</h2><p>{patients.length} {patients.length === 1 ? "record" : "records"} in your directory</p></div><input className="search-input" type="search" placeholder="Search name or email…" aria-label="Search patients by name or email" value={searchTerm} onChange={(event) => setSearchTerm(event.target.value)} /></div>
                  {patients.length === 0 ? <div className="empty-state"><span className="empty-icon">P</span><h3>No patients yet</h3><p>Add your first patient to get started.</p><button className="primary-button" onClick={openNewPatientForm}>Add patient</button></div> : filteredPatients.length === 0 ? <p className="empty-inline">No patients match your search.</p> : (
                    <div className="table-wrapper"><table><thead><tr><th>Patient</th><th>Phone</th><th>Address</th><th>Date of birth</th><th className="actions-heading">Actions</th></tr></thead><tbody>{filteredPatients.map((patient) => <tr key={patient.id}><td><div className="patient-cell"><span className="patient-avatar">{(`${patient.firstName || ""} ${patient.lastName || ""}`).trim().charAt(0).toUpperCase()}</span><div><strong>{patient.firstName} {patient.lastName}</strong><small>{patient.email}</small></div></div></td><td>{patient.phone || "—"}</td><td>{patient.address || "—"}</td><td>{patient.dateOfBirth || "—"}</td><td className="row-actions"><button className="small-button" onClick={() => handleEdit(patient)}>Edit</button><button className="small-button danger-button" onClick={() => handleDelete(patient)}>Delete</button></td></tr>)}</tbody></table></div>
                  )}
                </section>
              )}
            </>
          ) : (
            <div className="page-heading"><div><p className="eyebrow">WORKSPACE</p><h1>{activeLabel}</h1><p className="page-subtitle">Manage {activeLabel.toLowerCase()} in your clinic.</p></div></div>
          )}

          {activeSection !== "patients" && <section className="surface empty-state integration-state"><span className="empty-icon">{activeSection === "doctors" ? "D" : "A"}</span><h3>{activeLabel} module not connected</h3><p>The current backend branch exposes patient management only. Doctor and appointment list/create forms need verified API endpoints and request/response contracts before they can save or load real records.</p><button className="secondary-button" onClick={() => setActiveSection("patients")}>Return to patients</button></section>}
          <footer className="page-footer">CarePoint <span>•</span> Patient Management System</footer>
        </div>
      </main>
    </div>
  );
}
