"use client";

import { useCallback, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { apiRequest } from "@/lib/patientAPI";
import PatientRegistration from "@/app/components/PatientRegistration";
import DashboardSidebar from "@/app/components/DashboardSidebar";
import ConfirmationDialog from "@/app/components/ConfirmationDialog";

const sections = [
  { id: "patients", label: "Patients", icon: "P" },
  { id: "doctors", label: "Doctors", icon: "D" },
  { id: "appointments", label: "Appointments", icon: "A" },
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
  const [doctors, setDoctors] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [sectionLoading, setSectionLoading] = useState(false);
  const [doctorFormOpen, setDoctorFormOpen] = useState(false);
  const [selectedDoctor, setSelectedDoctor] = useState(null);
  const [selectedAppointment, setSelectedAppointment] = useState(null);
  const [appointmentFormOpen, setAppointmentFormOpen] = useState(false);
  const [formMessage, setFormMessage] = useState("");
  const [hostedPayment, setHostedPayment] = useState(null);
  const [confirmDialog, setConfirmDialog] = useState(null);
  const [doctorDraft, setDoctorDraft] = useState({
    firstName: "",
    lastName: "",
    qualification: "",
    specialization: "",
    email: "",
    phone: "",
    yearsOfExperience: "0",
    consultationFee: "0",
    languages: "",
  });
  const [appointmentDraft, setAppointmentDraft] = useState({
    patientId: "",
    doctorId: "",
    startAt: "",
    endAt: "",
    reasonForVisit: "",
    appointmentType: "IN_PERSON",
  });

  const normalizedSearch = searchTerm.trim().toLowerCase();
  const filteredPatients = patients.filter(
    (patient) =>
      `${patient.firstName || ""} ${patient.lastName || ""}`
        .toLowerCase()
        .includes(normalizedSearch) ||
      (patient.email || "").toLowerCase().includes(normalizedSearch),
  );

  const fetchPatients = useCallback(
    async (signal, showLoading = true) => {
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
          { method: "GET", token, signal },
        );
        if (!Array.isArray(data))
          throw new Error("Unexpected patient data received.");
        setPatients(data);
      } catch (err) {
        if (err.name !== "AbortError")
          setError(err.message || "Failed to fetch patients.");
      } finally {
        if (showLoading && !signal?.aborted) setLoading(false);
      }
    },
    [router],
  );

  useEffect(() => {
    const controller = new AbortController();
    fetchPatients(controller.signal);
    return () => controller.abort();
  }, [fetchPatients]);

  const fetchDoctors = useCallback(
    async (signal) => {
      const token = sessionStorage.getItem("token");
      if (!token) {
        router.replace("/login");
        return;
      }
      setSectionLoading(true);
      setError("");
      try {
        const data = await apiRequest(
          `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/doctors`,
          {
            method: "GET",
            token,
            signal,
          },
        );
        if (!Array.isArray(data))
          throw new Error("Unexpected doctor data received.");
        setDoctors(data);
      } catch (err) {
        if (err.name !== "AbortError")
          setError(err.message || "Failed to fetch doctors.");
      } finally {
        if (!signal?.aborted) setSectionLoading(false);
      }
    },
    [router],
  );

  const fetchAppointments = useCallback(
    async (signal) => {
      const token = sessionStorage.getItem("token");
      if (!token) {
        router.replace("/login");
        return;
      }
      setSectionLoading(true);
      setError("");
      try {
        const data = await apiRequest(
          `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/appointments`,
          {
            method: "GET",
            token,
            signal,
          },
        );
        if (!Array.isArray(data))
          throw new Error("Unexpected appointment data received.");
        setAppointments(data);
      } catch (err) {
        if (err.name !== "AbortError")
          setError(err.message || "Failed to fetch appointments.");
      } finally {
        if (!signal?.aborted) setSectionLoading(false);
      }
    },
    [router],
  );

  useEffect(() => {
    if (activeSection === "patients") return;
    const controller = new AbortController();
    if (activeSection === "doctors") fetchDoctors(controller.signal);
    if (activeSection === "appointments") {
      fetchDoctors(controller.signal);
      fetchAppointments(controller.signal);
    }
    return () => controller.abort();
  }, [activeSection, fetchDoctors, fetchAppointments]);

  useEffect(() => {
    const onReceiveCommunication = async (argument) => {
      if (!argument?.qstr) return;

      const parameters = new URLSearchParams(argument.qstr);
      const action = parameters.get("action");

      if (action?.toLowerCase() === "cancel") {
        setHostedPayment(null);
        setFormMessage("Checkout was closed. No appointment was booked.");
        return;
      }

      if (action !== "transactResponse") return;

      let transactionResponse;
      try {
        transactionResponse = JSON.parse(parameters.get("response") || "{}");
      } catch {
        setHostedPayment(null);
        setError("Authorize.Net returned an unreadable payment response.");
        return;
      }

      if (!hostedPayment?.pendingPaymentId || !transactionResponse.transId) {
        setHostedPayment(null);
        setError(
          "No transaction ID was returned. The appointment has not been confirmed.",
        );
        return;
      }

      const token = sessionStorage.getItem("token");
      if (!token) {
        router.replace("/login");
        return;
      }

      try {
        await apiRequest(
          `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/appointments/payments/verify`,
          {
            method: "POST",
            token,
            body: {
              pendingPaymentId: hostedPayment.pendingPaymentId,
              transactionId: String(transactionResponse.transId),
            },
          },
        );

        setHostedPayment(null);
        setAppointmentDraft({
          patientId: "",
          doctorId: "",
          startAt: "",
          endAt: "",
          reasonForVisit: "",
          appointmentType: "IN_PERSON",
        });
        setAppointmentFormOpen(false);
        setFormMessage("Payment verified. Appointment booked successfully.");
        await fetchAppointments(undefined);
      } catch (verificationError) {
        setHostedPayment(null);
        setError(
          verificationError.message || "Payment confirmation is pending.",
        );
        setFormMessage(
          "If your payment was deducted, do not pay again. Contact the clinic if the appointment does not appear.",
        );
      }
    };

    window.CommunicationHandler = {
      onReceiveCommunication,
    };

    return () => {
      if (
        window.CommunicationHandler?.onReceiveCommunication ===
        onReceiveCommunication
      ) {
        delete window.CommunicationHandler;
      }
    };
  }, [hostedPayment, fetchAppointments, router]);

  useEffect(() => {
    if (!hostedPayment) return;

    const form = document.getElementById("authorizeNetTokenForm");
    form?.submit();
  }, [hostedPayment]);

  function handlePatientSaved() {
    setSelectedPatient(null);
    setPatientFormOpen(false);
    fetchPatients(undefined, false);
  }

  function handleEdit(patient) {
    setSelectedPatient(patient);
    setPatientFormOpen(true);
  }

  function handleDelete(patient) {
    const patientName =
      `${patient.firstName || ""} ${patient.lastName || ""}`.trim();

    setConfirmDialog({
      title: "Delete patient record?",
      message: `This will permanently remove ${patientName} from the patient directory.`,
      confirmLabel: "Delete patient",
      onConfirm: () => performDeletePatient(patient),
    });
  }

  async function performDeletePatient(patient) {
    const token = sessionStorage.getItem("token");
    if (!token) {
      router.replace("/login");
      return;
    }
    setError("");
    try {
      await apiRequest(
        `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/patients/${patient.id}`,
        { method: "DELETE", token },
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

  function updateDoctorDraft(field, value) {
    setDoctorDraft((currentDraft) => ({
      ...currentDraft,
      [field]: value,
    }));
  }

  function updateAppointmentDraft(field, value) {
    setAppointmentDraft((currentDraft) => ({
      ...currentDraft,
      [field]: value,
    }));
  }

  function resetDoctorDraft() {
    setDoctorDraft({
      firstName: "",
      lastName: "",
      qualification: "",
      specialization: "",
      email: "",
      phone: "",
      yearsOfExperience: "0",
      consultationFee: "0",
      languages: "",
    });
  }

  function resetAppointmentDraft() {
    setAppointmentDraft({
      patientId: "",
      doctorId: "",
      startAt: "",
      endAt: "",
      reasonForVisit: "",
      appointmentType: "IN_PERSON",
    });
  }

  function closePatientForm() {
    setSelectedPatient(null);
    setPatientFormOpen(false);
  }

  function openDoctorForm() {
    setSelectedDoctor(null);
    resetDoctorDraft();
    setDoctorFormOpen(true);
    setFormMessage("");
  }

  function openAppointmentForm() {
    setSelectedAppointment(null);
    resetAppointmentDraft();
    setAppointmentFormOpen(true);
    setFormMessage("");
  }

  async function handleCreateDoctor(event) {
    event.preventDefault();
    setError("");
    setFormMessage("");
    const token = sessionStorage.getItem("token");
    if (!token) {
      router.replace("/login");
      return;
    }
    try {
      await apiRequest(
        `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/doctors${selectedDoctor ? `/${selectedDoctor.id}` : ""}`,
        {
          method: selectedDoctor ? "PUT" : "POST",
          token,
          body: {
            firstName: doctorDraft.firstName.trim(),
            lastName: doctorDraft.lastName.trim(),
            qualification: doctorDraft.qualification.trim(),
            specialization: doctorDraft.specialization.trim(),
            email: doctorDraft.email.trim() || null,
            phone: doctorDraft.phone.trim(),
            yearsOfExperience: Number(doctorDraft.yearsOfExperience),
            consultationFee: Number(doctorDraft.consultationFee),
            languages: doctorDraft.languages
              .split(",")
              .map((value) => value.trim())
              .filter(Boolean),
          },
        },
      );
      setDoctorDraft({
        firstName: "",
        lastName: "",
        qualification: "",
        specialization: "",
        email: "",
        phone: "",
        yearsOfExperience: "0",
        consultationFee: "0",
        languages: "",
      });
      setDoctorFormOpen(false);
      setSelectedDoctor(null);
      setFormMessage(
        selectedDoctor
          ? "Doctor updated successfully."
          : "Doctor registered successfully.",
      );
      await fetchDoctors(undefined);
    } catch (err) {
      setError(err.message || "Unable to register doctor.");
    }
  }

  async function handleCreateAppointment(event) {
    event.preventDefault();
    setError("");
    setFormMessage("");
    const token = sessionStorage.getItem("token");
    if (!token) {
      router.replace("/login");
      return;
    }
    try {
      const appointmentPayload = {
        patientId: appointmentDraft.patientId,
        doctorId: appointmentDraft.doctorId,
        startAt: appointmentDraft.startAt,
        endAt: appointmentDraft.endAt,
        reasonForVisit: appointmentDraft.reasonForVisit.trim(),
        appointmentType: appointmentDraft.appointmentType,
      };

      if (!selectedAppointment) {
        const checkout = await apiRequest(
          `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/appointments/payments/checkout`,
          { method: "POST", token, body: appointmentPayload },
        );

        if (
          !checkout?.paymentToken ||
          !checkout?.paymentUrl ||
          !checkout?.pendingPaymentId
        ) {
          throw new Error(
            "The server did not return the Authorize.Net payment details.",
          );
        }

        setHostedPayment(checkout);
        setFormMessage(
          "Complete the payment in the secure Authorize.Net form.",
        );
        return;
      }

      await apiRequest(
        `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/appointments/${selectedAppointment.id}`,
        {
          method: "PUT",
          token,
          body: appointmentPayload,
        },
      );
      setAppointmentDraft({
        patientId: "",
        doctorId: "",
        startAt: "",
        endAt: "",
        reasonForVisit: "",
        appointmentType: "IN_PERSON",
      });
      setAppointmentFormOpen(false);
      setSelectedAppointment(null);
      setFormMessage("Appointment updated successfully.");
      await fetchAppointments(undefined);
    } catch (err) {
      setError(err.message || "Unable to book appointment.");
    }
  }

  function editDoctor(doctor) {
    setSelectedDoctor(doctor);

    setDoctorDraft({
      firstName: doctor.firstName || "",
      lastName: doctor.lastName || "",
      qualification: doctor.qualification || "",
      specialization: doctor.specialization || "",
      email: doctor.email || "",
      phone: doctor.phone || "",
      yearsOfExperience: String(doctor.yearsOfExperience ?? 0),
      consultationFee: String(doctor.consultationFee ?? 0),
      languages: (doctor.languages || []).join(", "),
    });

    setDoctorFormOpen(true);
    setFormMessage("");
    setError("");
  }
  function deleteDoctor(doctor) {
    setConfirmDialog({
      title: "Deactivate doctor?",
      message: `Dr. ${doctor.firstName} ${doctor.lastName} will be marked inactive. Historical appointments will be retained.`,
      confirmLabel: "Deactivate",
      onConfirm: () => performDoctorDeactivation(doctor),
    });
  }
  async function performDoctorDeactivation(doctor) {
    const token = sessionStorage.getItem("token");

    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      await apiRequest(
        `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/doctors/${doctor.id}`,
        { method: "DELETE", token },
      );

      setFormMessage("Doctor deactivated; history retained.");
      await fetchDoctors(undefined);
    } catch (err) {
      setError(err.message || "Unable to deactivate doctor.");
    }
  }
  function editAppointment(appointment) {
    const isLocked =
      appointment.status === "CANCELLED" || appointment.status === "COMPLETED";

    if (isLocked) {
      setError("Cancelled or completed appointments cannot be edited.");
      return;
    }

    setSelectedAppointment(appointment);
    setAppointmentDraft({
      patientId: appointment.patientId,
      doctorId: appointment.doctorId,
      startAt: appointment.startAt?.slice(0, 16) || "",
      endAt: appointment.endAt?.slice(0, 16) || "",
      reasonForVisit: appointment.reasonForVisit || "",
      appointmentType: appointment.appointmentType || "IN_PERSON",
    });

    setAppointmentFormOpen(true);
    setFormMessage("");
    setError("");
  }
  function cancelAppointment(a) {
    setConfirmDialog({
      title: "Cancel appointment?",
      message: `Cancel ${a.patientName}'s appointment with Dr. ${a.doctorName}? The appointment record will be retained as cancelled.`,
      confirmLabel: "Cancel appointment",
      onConfirm: () => performAppointmentCancellation(a),
    });
  }
  async function performAppointmentCancellation(appointment) {
    const token = sessionStorage.getItem("token");

    if (!token) {
      router.replace("/login");
      return;
    }

    try {
      await apiRequest(
        `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/appointments/${appointment.id}`,
        { method: "DELETE", token },
      );

      setFormMessage("Appointment cancelled.");
      await fetchAppointments(undefined);
    } catch (err) {
      setError(err.message || "Unable to cancel appointment.");
    }
  }

  function handleLogout() {
    sessionStorage.removeItem("token");
    router.replace("/login");
  }

  if (loading)
    return <div className="app-loading">Loading your dashboard…</div>;

  const activeLabel = sections.find((item) => item.id === activeSection)?.label;

  return (
    <div className="app-shell">
      <DashboardSidebar
        sections={sections}
        activeSection={activeSection}
        onNavigate={(sectionId) => {
          setActiveSection(sectionId);
          setPatientFormOpen(false);
          setSelectedPatient(null);
          setError("");
        }}
        onLogout={handleLogout}
      />
      <main className="main-area">
        <header className="topbar">
          <span className="breadcrumb">
            Workspace <span>/</span> {activeLabel}
          </span>
          <span className="status-pill">
            <span /> Local environment
          </span>
        </header>
        <div className="content-area">
          {activeSection === "patients" ? (
            <>
              <div className="page-heading">
                <div>
                  <p className="eyebrow">DIRECTORY</p>
                  <h1>Patients</h1>
                  <p className="page-subtitle">
                    Manage patient records and personal information.
                  </p>
                </div>
                {!patientFormOpen && (
                  <button
                    className="primary-button"
                    onClick={openNewPatientForm}
                  >
                    <span>＋</span> Add patient
                  </button>
                )}
              </div>

              {error && (
                <p className="alert-error" role="alert">
                  {error}
                </p>
              )}

              {patientFormOpen ? (
                <section className="surface form-surface">
                  <div className="surface-heading">
                    <div>
                      <h2>
                        {selectedPatient ? "Edit patient" : "Add a patient"}
                      </h2>
                      <p>
                        {selectedPatient
                          ? "Update the details below."
                          : "Enter the details to create a patient record."}
                      </p>
                    </div>
                    <button
                      className="text-button"
                      type="button"
                      onClick={closePatientForm}
                    >
                      Cancel
                    </button>
                  </div>
                  <PatientRegistration
                    selectedPatient={selectedPatient}
                    onPatientSaved={handlePatientSaved}
                    onCancelEdit={closePatientForm}
                  />
                </section>
              ) : (
                <section className="surface">
                  <div className="list-toolbar">
                    <div>
                      <h2>Patient records</h2>
                      <p>
                        {patients.length}{" "}
                        {patients.length === 1 ? "record" : "records"} in your
                        directory
                      </p>
                    </div>
                    <input
                      className="search-input"
                      type="search"
                      placeholder="Search name or email…"
                      aria-label="Search patients by name or email"
                      value={searchTerm}
                      onChange={(event) => setSearchTerm(event.target.value)}
                    />
                  </div>
                  {patients.length === 0 ? (
                    <div className="empty-state">
                      <span className="empty-icon">P</span>
                      <h3>No patients yet</h3>
                      <p>Add your first patient to get started.</p>
                      <button
                        className="primary-button"
                        onClick={openNewPatientForm}
                      >
                        Add patient
                      </button>
                    </div>
                  ) : filteredPatients.length === 0 ? (
                    <p className="empty-inline">
                      No patients match your search.
                    </p>
                  ) : (
                    <div className="table-wrapper">
                      <table>
                        <thead>
                          <tr>
                            <th>Patient</th>
                            <th>Phone</th>
                            <th>Address</th>
                            <th>Date of birth</th>
                            <th className="actions-heading">Actions</th>
                          </tr>
                        </thead>
                        <tbody>
                          {filteredPatients.map((patient) => (
                            <tr key={patient.id}>
                              <td>
                                <div className="patient-cell">
                                  <div>
                                    <strong>
                                      {patient.firstName} {patient.lastName}
                                    </strong>
                                    <small>{patient.email}</small>
                                  </div>
                                </div>
                              </td>
                              <td>{patient.phone || "—"}</td>
                              <td>{patient.address || "—"}</td>
                              <td>{patient.dateOfBirth || "—"}</td>
                              <td className="row-actions">
                                <button
                                  className="small-button"
                                  onClick={() => handleEdit(patient)}
                                >
                                  Edit
                                </button>
                                <button
                                  className="small-button danger-button"
                                  onClick={() => handleDelete(patient)}
                                >
                                  Delete
                                </button>
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </section>
              )}
            </>
          ) : null}

          {activeSection === "doctors" && (
            <>
              <div className="page-heading">
                <div>
                  <p className="eyebrow">CLINICAL TEAM</p>
                  <h1>Doctors</h1>
                  <p className="page-subtitle">
                    Manage doctors registered with your clinic.
                  </p>
                </div>
                {!doctorFormOpen && (
                  <button className="primary-button" onClick={openDoctorForm}>
                    <span>＋</span> Add doctor
                  </button>
                )}
              </div>
              {error && (
                <p className="alert-error" role="alert">
                  {error}
                </p>
              )}
              {formMessage && (
                <p className="success-message" role="status">
                  {formMessage}
                </p>
              )}
              {doctorFormOpen ? (
                <section className="surface form-surface">
                  <div className="surface-heading">
                    <div>
                      <h2>
                        {selectedDoctor ? "Edit doctor" : "Register a doctor"}
                      </h2>
                      <p>Doctor details are saved to the clinic database.</p>
                    </div>
                    <button
                      className="text-button"
                      type="button"
                      onClick={() => {
                        setDoctorFormOpen(false);
                        setSelectedDoctor(null);
                      }}
                    >
                      Cancel
                    </button>
                  </div>
                  <form className="form-grid" onSubmit={handleCreateDoctor}>
                    <label>
                      First name
                      <input
                        required
                        maxLength="100"
                        value={doctorDraft.firstName}
                        onChange={(event) =>
                          updateDoctorDraft("firstName", event.target.value)
                        }
                      />
                    </label>
                    <label>
                      Last name
                      <input
                        required
                        maxLength="100"
                        value={doctorDraft.lastName}
                        onChange={(event) =>
                          updateDoctorDraft("lastName", event.target.value)
                        }
                      />
                    </label>
                    <label>
                      Qualification
                      <input
                        required
                        maxLength="150"
                        placeholder="MBBS, MD"
                        value={doctorDraft.qualification}
                        onChange={(event) =>
                          updateDoctorDraft("qualification", event.target.value)
                        }
                      />
                    </label>
                    <label>
                      Specialization
                      <input
                        required
                        maxLength="100"
                        placeholder="Cardiology"
                        value={doctorDraft.specialization}
                        onChange={(event) =>
                          updateDoctorDraft(
                            "specialization",
                            event.target.value,
                          )
                        }
                      />
                    </label>
                    <label>
                      Email (optional)
                      <input
                        type="email"
                        value={doctorDraft.email}
                        onChange={(event) =>
                          updateDoctorDraft("email", event.target.value)
                        }
                      />
                    </label>
                    <label>
                      Phone
                      <input
                        required
                        type="tel"
                        maxLength="30"
                        value={doctorDraft.phone}
                        onChange={(event) =>
                          updateDoctorDraft("phone", event.target.value)
                        }
                      />
                    </label>
                    <label>
                      Years of experience
                      <input
                        required
                        type="number"
                        min="0"
                        value={doctorDraft.yearsOfExperience}
                        onChange={(event) =>
                          updateDoctorDraft(
                            "yearsOfExperience",
                            event.target.value,
                          )
                        }
                      />
                    </label>
                    <label>
                      Consultation fee (USD)
                      <input
                        required
                        type="number"
                        min="0"
                        step="0.01"
                        value={doctorDraft.consultationFee}
                        onChange={(event) =>
                          updateDoctorDraft(
                            "consultationFee",
                            event.target.value,
                          )
                        }
                      />
                    </label>
                    <label className="form-wide">
                      Languages (comma-separated)
                      <input
                        placeholder="English, Tamil, Hindi"
                        value={doctorDraft.languages}
                        onChange={(event) =>
                          updateDoctorDraft("languages", event.target.value)
                        }
                      />
                    </label>
                    <button className="primary-button" type="submit">
                      {selectedDoctor ? "Update doctor" : "Save doctor"}
                    </button>
                  </form>
                </section>
              ) : (
                <section className="surface">
                  <div className="list-toolbar">
                    <div>
                      <h2>Doctor directory</h2>
                      <p>
                        {doctors.length}{" "}
                        {doctors.length === 1 ? "doctor" : "doctors"} registered
                      </p>
                    </div>
                  </div>
                  {sectionLoading ? (
                    <p className="empty-inline">Loading doctors…</p>
                  ) : doctors.length === 0 ? (
                    <div className="empty-state">
                      <span className="empty-icon">D</span>
                      <h3>No doctors registered</h3>
                      <p>
                        Add a doctor to make them available for appointment
                        booking.
                      </p>
                      <button
                        className="primary-button"
                        onClick={() => setDoctorFormOpen(true)}
                      >
                        Add doctor
                      </button>
                    </div>
                  ) : (
                    <div className="table-wrapper">
                      <table>
                        <thead>
                          <tr>
                            <th>Doctor</th>
                            <th>Specialization</th>
                            <th>Phone</th>
                            <th>Experience</th>
                            <th>Consultation fee</th>
                            <th>Status</th>
                            <th>Actions</th>
                          </tr>
                        </thead>
                        <tbody>
                          {doctors.map((doctor) => (
                            <tr key={doctor.id}>
                              <td>
                                <div className="patient-cell">
                                  <div>
                                    <strong>
                                      Dr. {doctor.firstName} {doctor.lastName}
                                    </strong>
                                    <small>
                                      {doctor.qualification}
                                      {doctor.email ? ` · ${doctor.email}` : ""}
                                    </small>
                                  </div>
                                </div>
                              </td>
                              <td>{doctor.specialization}</td>
                              <td>{doctor.phone}</td>
                              <td>{doctor.yearsOfExperience} years</td>
                              <td>
                                {Number(doctor.consultationFee).toLocaleString(
                                  undefined,
                                  { style: "currency", currency: "USD" },
                                )}
                              </td>
                              <td>
                                <span
                                  className={`status-badge ${doctor.active ? "status-active" : "status-inactive"}`}
                                >
                                  {doctor.active ? "Active" : "Inactive"}
                                </span>
                              </td>
                              <td className="row-actions">
                                <button
                                  className="small-button"
                                  onClick={() => editDoctor(doctor)}
                                  disabled={!doctor.active}
                                >
                                  Edit
                                </button>
                                <button
                                  className="small-button danger-button"
                                  onClick={() => deleteDoctor(doctor)}
                                  disabled={!doctor.active}
                                >
                                  Delete
                                </button>
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </section>
              )}
            </>
          )}

          {activeSection === "appointments" && (
            <>
              <div className="page-heading">
                <div>
                  <p className="eyebrow">SCHEDULING</p>
                  <h1>Appointments</h1>
                  <p className="page-subtitle">
                    Book and review appointments for your patients.
                  </p>
                </div>
                {!appointmentFormOpen && (
                  <button
                    className="primary-button"
                    onClick={openAppointmentForm}
                  >
                    <span>＋</span> Book appointment
                  </button>
                )}
              </div>
              {error && (
                <p className="alert-error" role="alert">
                  {error}
                </p>
              )}
              {formMessage && (
                <p className="success-message" role="status">
                  {formMessage}
                </p>
              )}
              {appointmentFormOpen ? (
                <section className="surface form-surface">
                  <div className="surface-heading">
                    <div>
                      <h2>
                        {selectedAppointment
                          ? "Edit appointment"
                          : "Book an appointment"}
                      </h2>
                      <p>Select an existing patient and an active doctor.</p>
                    </div>
                    <button
                      className="text-button"
                      type="button"
                      onClick={() => {
                        setAppointmentFormOpen(false);
                        setSelectedAppointment(null);
                      }}
                    >
                      Cancel
                    </button>
                  </div>
                  <form
                    className="form-grid"
                    onSubmit={handleCreateAppointment}
                  >
                    <label>
                      Patient
                      <select
                        required
                        value={appointmentDraft.patientId}
                        onChange={(event) =>
                          updateAppointmentDraft(
                            "patientId",
                            event.target.value,
                          )
                        }
                      >
                        <option value="">Select patient</option>
                        {patients.map((patient) => (
                          <option key={patient.id} value={patient.id}>
                            {patient.firstName} {patient.lastName} ·{" "}
                            {patient.email}
                          </option>
                        ))}
                      </select>
                    </label>
                    <label>
                      Doctor
                      <select
                        required
                        value={appointmentDraft.doctorId}
                        onChange={(event) =>
                          updateAppointmentDraft("doctorId", event.target.value)
                        }
                      >
                        <option value="">Select doctor</option>
                        {doctors
                          .filter((doctor) => doctor.active)
                          .map((doctor) => (
                            <option key={doctor.id} value={doctor.id}>
                              Dr. {doctor.firstName} {doctor.lastName} ·{" "}
                              {doctor.specialization}
                            </option>
                          ))}
                      </select>
                    </label>
                    <label>
                      Start date and time
                      <input
                        required
                        type="datetime-local"
                        value={appointmentDraft.startAt}
                        onChange={(event) =>
                          updateAppointmentDraft("startAt", event.target.value)
                        }
                      />
                    </label>
                    <label>
                      End date and time
                      <input
                        required
                        type="datetime-local"
                        min={appointmentDraft.startAt || undefined}
                        value={appointmentDraft.endAt}
                        onChange={(event) =>
                          updateAppointmentDraft("endAt", event.target.value)
                        }
                      />
                    </label>
                    <label>
                      Appointment type
                      <select
                        value={appointmentDraft.appointmentType}
                        onChange={(event) =>
                          updateAppointmentDraft(
                            "appointmentType",
                            event.target.value,
                          )
                        }
                      >
                        <option value="IN_PERSON">In person</option>
                        <option value="TELECONSULTATION">
                          Teleconsultation
                        </option>
                      </select>
                    </label>
                    <label className="form-wide">
                      Reason for visit
                      <textarea
                        rows="3"
                        maxLength="1000"
                        value={appointmentDraft.reasonForVisit}
                        onChange={(event) =>
                          updateAppointmentDraft(
                            "reasonForVisit",
                            event.target.value,
                          )
                        }
                      />
                    </label>
                    <button
                      className="primary-button"
                      type="submit"
                      disabled={
                        !patients.length ||
                        !doctors.some((doctor) => doctor.active)
                      }
                    >
                      {selectedAppointment
                        ? "Update appointment"
                        : "Book appointment"}
                    </button>
                    {(!patients.length ||
                      !doctors.some((doctor) => doctor.active)) && (
                      <p className="form-hint">
                        Register at least one patient and one active doctor
                        before booking.
                      </p>
                    )}
                  </form>
                </section>
              ) : (
                <section className="surface">
                  <div className="list-toolbar">
                    <div>
                      <h2>Appointment schedule</h2>
                      <p>
                        {appointments.length}{" "}
                        {appointments.length === 1
                          ? "appointment"
                          : "appointments"}{" "}
                        recorded
                      </p>
                    </div>
                  </div>
                  {sectionLoading ? (
                    <p className="empty-inline">Loading appointments…</p>
                  ) : appointments.length === 0 ? (
                    <div className="empty-state">
                      <span className="empty-icon">A</span>
                      <h3>No appointments yet</h3>
                      <p>
                        Appointments will appear here after they are booked.
                      </p>
                      <button
                        className="primary-button"
                        onClick={() => setAppointmentFormOpen(true)}
                      >
                        Book appointment
                      </button>
                    </div>
                  ) : (
                    <div className="table-wrapper">
                      <table>
                        <thead>
                          <tr>
                            <th>Patient</th>
                            <th>Doctor</th>
                            <th>Date and time</th>
                            <th>Type</th>
                            <th>Status</th>
                            <th>Reason</th>
                            <th>Actions</th>
                          </tr>
                        </thead>
                        <tbody>
                          {appointments.map((appointment) => (
                            <tr key={appointment.id}>
                              <td>{appointment.patientName}</td>
                              <td>
                                <strong>Dr. {appointment.doctorName}</strong>
                                <small className="table-subtext">
                                  {appointment.doctorSpecialization}
                                </small>
                              </td>
                              <td>
                                {new Date(appointment.startAt).toLocaleString()}
                                <small className="table-subtext">
                                  Until{" "}
                                  {new Date(
                                    appointment.endAt,
                                  ).toLocaleTimeString([], {
                                    hour: "2-digit",
                                    minute: "2-digit",
                                  })}
                                </small>
                              </td>
                              <td>
                                {appointment.appointmentType ===
                                "TELECONSULTATION"
                                  ? "Teleconsultation"
                                  : "In person"}
                              </td>
                              <td>
                                <span
                                  className={`status-badge ${appointment.status === "BOOKED" ? "status-scheduled" : appointment.status === "COMPLETED" ? "status-completed" : "status-cancelled"}`}
                                >
                                  {appointment.status === "BOOKED"
                                    ? "Scheduled"
                                    : appointment.status}
                                </span>
                              </td>
                              <td>{appointment.reasonForVisit || "—"}</td>
                              <td className="row-actions">
                                <button
                                  className="small-button"
                                  onClick={() => editAppointment(appointment)}
                                  disabled={appointment.status !== "BOOKED"}
                                >
                                  Edit
                                </button>
                                <button
                                  className="small-button danger-button"
                                  onClick={() => cancelAppointment(appointment)}
                                  disabled={appointment.status !== "BOOKED"}
                                >
                                  Cancel
                                </button>
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </section>
              )}
            </>
          )}
          <footer className="page-footer">
            CarePoint <span>•</span> Patient Management System
          </footer>
          {hostedPayment && (
            <div
              role="dialog"
              aria-modal="true"
              aria-label="Authorize.Net secure payment"
              style={{
                position: "fixed",
                inset: 0,
                zIndex: 1000,
                background: "rgba(15, 23, 42, 0.72)",
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                padding: "20px",
              }}
            >
              <section
                style={{
                  background: "#fff",
                  width: "min(760px, 100%)",
                  maxHeight: "95vh",
                  overflow: "auto",
                  borderRadius: "12px",
                  padding: "20px",
                }}
              >
                <h2 style={{ margin: 0 }}>Secure appointment payment</h2>
                <p>
                  Complete your payment securely through Authorize.Net. The
                  appointment is booked only after the payment is verified. Use
                  the Cancel option inside the payment form if you do not want
                  to continue.
                </p>
                <iframe
                  title="Authorize.Net payment form"
                  name="authorizeNetPaymentFrame"
                  style={{ width: "100%", minHeight: "620px", border: 0 }}
                />
                <form
                  id="authorizeNetTokenForm"
                  action={hostedPayment.paymentUrl}
                  method="POST"
                  target="authorizeNetPaymentFrame"
                >
                  <input
                    type="hidden"
                    name="token"
                    value={hostedPayment.paymentToken}
                  />
                </form>
              </section>
            </div>
          )}
          <ConfirmationDialog
            dialog={confirmDialog}
            onClose={() => setConfirmDialog(null)}
            onConfirm={async () => {
              const action = confirmDialog?.onConfirm;
              setConfirmDialog(null);
              await action?.();
            }}
          />
        </div>
      </main>
    </div>
  );
}
