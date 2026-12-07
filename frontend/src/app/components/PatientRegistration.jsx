"use client";

import { useEffect, useState } from "react";
import { apiRequest } from "@/lib/patientAPI";

const emptyForm = {
  firstName: "", lastName: "", gender: "", email: "", phone: "",
  address: "", dateOfBirth: "", registeredDate: "", bloodGroup: "",
  emergencyContact: { name: "", phone: "", relation: "" },
  medicalHistory: "", allergies: "", currentMedications: ""
};

export default function PatientRegistration({ onPatientSaved, onCancelEdit, selectedPatient }) {
  const [form, setForm] = useState(emptyForm);
  const [submitting, setSubmitting] = useState(false);
  const [successMessage, setSuccessMessage] = useState("");
  const [errorMessage, setErrorMessage] = useState("");

  useEffect(() => {
    setErrorMessage("");
    setSuccessMessage("");
    if (selectedPatient) {
      setForm({ ...emptyForm, ...selectedPatient,
        emergencyContact: selectedPatient.emergencyContact || emptyForm.emergencyContact,
        registeredDate: selectedPatient.registeredDate || ""
      });
    } else {
      setForm(emptyForm);
    }
  }, [selectedPatient]);

  const change = (field, value) => setForm(prev => ({ ...prev, [field]: value }));
  const changeEmergency = (field, value) => setForm(prev => ({
    ...prev, emergencyContact: { ...prev.emergencyContact, [field]: value }
  }));

  async function handleSubmit(event) {
    event.preventDefault();
    setSuccessMessage("");
    setErrorMessage("");
    const token = sessionStorage.getItem("token");
    if (!token) { setErrorMessage("Please log in before registering a patient."); return; }
    const payload = {
      ...form,
      firstName: form.firstName.trim(),
      lastName: form.lastName.trim(),
      email: form.email.trim(),
      ...(!form.registeredDate ? { registeredDate: undefined } : {})
    };
    const url = selectedPatient
      ? `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/patients/${selectedPatient.id}`
      : `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/patients`;
    try {
      setSubmitting(true);
      await apiRequest(url, { method: selectedPatient ? "PUT" : "POST", token, body: payload });
      setSuccessMessage(selectedPatient ? "Patient updated successfully!" : "Patient registered successfully!");
      if (!selectedPatient) setForm(emptyForm);
      onPatientSaved?.();
    } catch (error) {
      setErrorMessage(error.message || "Unable to save patient.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={handleSubmit}>
      {successMessage && <p role="status">{successMessage}</p>}
      {errorMessage && <p role="alert">{errorMessage}</p>}
      <label htmlFor="firstName">First name</label>
      <input id="firstName" value={form.firstName} onChange={e=>change("firstName",e.target.value)} required />
      <label htmlFor="lastName">Last name</label>
      <input id="lastName" value={form.lastName} onChange={e=>change("lastName",e.target.value)} required />
      <label htmlFor="gender">Gender</label>
      <input id="gender" value={form.gender || ""} onChange={e=>change("gender",e.target.value)} />
      <label htmlFor="email">Email</label>
      <input id="email" type="email" value={form.email} onChange={e=>change("email",e.target.value)} required />
      <label htmlFor="phone">Phone</label>
      <input id="phone" type="tel" value={form.phone} onChange={e=>change("phone",e.target.value)} required />
      <label htmlFor="address">Address</label>
      <input id="address" value={form.address} onChange={e=>change("address",e.target.value)} required />
      <label htmlFor="dateOfBirth">Date of birth</label>
      <input id="dateOfBirth" type="date" value={form.dateOfBirth} onChange={e=>change("dateOfBirth",e.target.value)} required />
      {!selectedPatient && <>
        <label htmlFor="registeredDate">Registered date (optional; defaults to today)</label>
        <input id="registeredDate" type="date" value={form.registeredDate} onChange={e=>change("registeredDate",e.target.value)} />
      </>}
      <label htmlFor="bloodGroup">Blood group</label>
      <input id="bloodGroup" value={form.bloodGroup || ""} onChange={e=>change("bloodGroup",e.target.value)} />
      <fieldset>
        <legend>Emergency contact</legend>
        <label htmlFor="emergencyName">Name</label>
        <input id="emergencyName" value={form.emergencyContact?.name || ""} onChange={e=>changeEmergency("name",e.target.value)} />
        <label htmlFor="emergencyPhone">Phone</label>
        <input id="emergencyPhone" value={form.emergencyContact?.phone || ""} onChange={e=>changeEmergency("phone",e.target.value)} />
        <label htmlFor="emergencyRelation">Relationship</label>
        <input id="emergencyRelation" value={form.emergencyContact?.relation || ""} onChange={e=>changeEmergency("relation",e.target.value)} />
      </fieldset>
      <label htmlFor="medicalHistory">Medical history</label>
      <textarea id="medicalHistory" value={form.medicalHistory || ""} onChange={e=>change("medicalHistory",e.target.value)} />
      <label htmlFor="allergies">Allergies</label>
      <textarea id="allergies" value={form.allergies || ""} onChange={e=>change("allergies",e.target.value)} />
      <label htmlFor="currentMedications">Current medications</label>
      <textarea id="currentMedications" value={form.currentMedications || ""} onChange={e=>change("currentMedications",e.target.value)} />
      <button type="submit" disabled={submitting}>{submitting ? "Saving..." : selectedPatient ? "Update Patient" : "Register Patient"}</button>
      {selectedPatient && <button type="button" onClick={onCancelEdit} disabled={submitting}>Cancel Edit</button>}
    </form>
  );
}
