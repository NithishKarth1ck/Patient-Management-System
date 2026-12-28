"use client";
import { useEffect, useMemo, useState } from "react";
import { apiRequest } from "@/lib/patientAPI";

const emptyForm = {
  firstName: "",
  lastName: "",
  gender: "",
  email: "",
  phone: "",
  address: "",
  dateOfBirth: "",
  registeredDate: "",
  bloodGroup: "",
  patientCategory: "GENERAL",
  emergencyContactName: "",
  emergencyContactPhone: "",
  emergencyContactRelation: "",
  medicalHistory: "",
  allergies: "",
  currentMedications: "",
};
function ageFromDob(value) {
  if (!value) return "";

  const birthDate = new Date(value + "T00:00:00");
  const today = new Date();

  let age = today.getFullYear() - birthDate.getFullYear();
  const birthdayHasNotOccurred =
    today.getMonth() < birthDate.getMonth() ||
    (today.getMonth() === birthDate.getMonth() &&
      today.getDate() < birthDate.getDate());

  if (birthdayHasNotOccurred) {
    age -= 1;
  }

  return age >= 0 ? age : "";
}
export default function PatientRegistration({
  onPatientSaved,
  onCancelEdit,
  selectedPatient,
}) {
  const [form, setForm] = useState(emptyForm);
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState("");
  useEffect(() => {
    setErrorMessage("");

    if (selectedPatient) {
      setForm({
        ...emptyForm,
        ...selectedPatient,
        patientCategory: selectedPatient.patientCategory || "GENERAL",
      });
      return;
    }

    setForm({ ...emptyForm });
  }, [selectedPatient]);
  const age = useMemo(() => ageFromDob(form.dateOfBirth), [form.dateOfBirth]);

  function change(field, value) {
    setForm((currentForm) => ({
      ...currentForm,
      [field]: value,
    }));
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setErrorMessage("");

    const token = sessionStorage.getItem("token");
    if (!token) {
      setErrorMessage("Please log in before saving a patient.");
      return;
    }

    const payload = {
      ...form,
      firstName: form.firstName.trim(),
      lastName: form.lastName.trim(),
      email: form.email.trim(),
      phone: form.phone.trim(),
      address: form.address.trim(),
      patientCategory: form.patientCategory || "GENERAL",
    };

    if (!form.registeredDate) {
      payload.registeredDate = undefined;
    }

    const patientUrl = selectedPatient
      ? `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/patients/${selectedPatient.id}`
      : `${process.env.NEXT_PUBLIC_API_BASE_URL}/api/patients`;

    const requestMethod = selectedPatient ? "PUT" : "POST";

    try {
      setSubmitting(true);

      await apiRequest(patientUrl, {
        method: requestMethod,
        token,
        body: payload,
      });

      onPatientSaved?.();
    } catch (err) {
      setErrorMessage(err.message || "Unable to save patient.");
    } finally {
      setSubmitting(false);
    }
  }
  return (
    <form className="patient-detail-form" onSubmit={handleSubmit}>
      <div className="patient-form-intro">
        <div>
          <h3>Patient details</h3>
          <p>
            {selectedPatient
              ? "Update the patient record"
              : "New patient · UHID assigned on save"}
          </p>
        </div>
        {selectedPatient?.id && (
          <span className="uhid-chip">
            Record · {selectedPatient.id.slice(0, 8).toUpperCase()}
          </span>
        )}
      </div>
      {errorMessage && (
        <p className="alert-error" role="alert">
          {errorMessage}
        </p>
      )}
      <div className="patient-form-grid">
        <div className="field-span-two">
          <label htmlFor="patientPhone">Mobile number</label>
          <div className="phone-field">
            <span className="country-code">+91</span>
            <input
              id="patientPhone"
              type="tel"
              maxLength="30"
              required
              value={form.phone}
              onChange={(event) => change("phone", event.target.value)}
              placeholder="Mobile number"
            />
          </div>
        </div>
        <label>
          First name
          <input
            required
            maxLength="100"
            value={form.firstName}
            onChange={(e) => change("firstName", e.target.value)}
          />
        </label>
        <label>
          Last name
          <input
            required
            maxLength="100"
            value={form.lastName}
            onChange={(e) => change("lastName", e.target.value)}
          />
        </label>
        <label>
          Email address
          <input
            type="email"
            required
            value={form.email}
            onChange={(e) => change("email", e.target.value)}
          />
        </label>
        <label>
          Age <span className="field-note">Calculated from DOB</span>
          <input
            readOnly
            value={age === "" ? "—" : age + " years"}
            aria-label="Age calculated from date of birth"
          />
        </label>
        <label>
          Date of birth
          <input
            type="date"
            required
            max={new Date().toISOString().slice(0, 10)}
            value={form.dateOfBirth}
            onChange={(event) => change("dateOfBirth", event.target.value)}
          />
        </label>
        <fieldset className="choice-field">
          <legend>Sex</legend>
          <div className="choice-row">
            {["Female", "Male", "Other"].map((v) => (
              <button
                type="button"
                key={v}
                className={
                  form.gender === v ? "choice-button selected" : "choice-button"
                }
                aria-pressed={form.gender === v}
                onClick={() => change("gender", v)}
              >
                {v}
              </button>
            ))}
          </div>
        </fieldset>
        <label className="field-span-two">
          Address
          <input
            required
            maxLength="500"
            value={form.address}
            onChange={(event) => change("address", event.target.value)}
            placeholder="Street, locality, city"
          />
        </label>
        <fieldset className="choice-field field-span-two">
          <legend>Patient category</legend>
          <div className="choice-row category-row">
            {[
              ["GENERAL", "General"],
              ["SENIOR_CITIZEN", "Senior citizen"],
              ["STAFF", "Staff"],
              ["CORPORATE", "Corporate"],
            ].map(([v, label]) => (
              <button
                type="button"
                key={v}
                className={
                  form.patientCategory === v
                    ? "choice-button selected"
                    : "choice-button"
                }
                aria-pressed={form.patientCategory === v}
                onClick={() => change("patientCategory", v)}
              >
                {label}
              </button>
            ))}
          </div>
        </fieldset>
        <label>
          Blood group
          <select
            value={form.bloodGroup || ""}
            onChange={(e) => change("bloodGroup", e.target.value)}
          >
            <option value="">Not specified</option>
            {["A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"].map((v) => (
              <option key={v}>{v}</option>
            ))}
          </select>
        </label>
        <label>
          Registration date
          <input
            type="date"
            value={form.registeredDate || ""}
            onChange={(e) => change("registeredDate", e.target.value)}
          />
        </label>
      </div>
      <details className="patient-extra">
        <summary>Emergency contact & medical information</summary>
        <div className="patient-form-grid extra-grid">
          <label>
            Emergency contact name
            <input
              value={form.emergencyContactName || ""}
              onChange={(e) => change("emergencyContactName", e.target.value)}
            />
          </label>
          <label>
            Emergency contact phone
            <input
              type="tel"
              value={form.emergencyContactPhone || ""}
              onChange={(event) =>
                change("emergencyContactPhone", event.target.value)
              }
            />
          </label>
          <label>
            Relationship
            <input
              value={form.emergencyContactRelation || ""}
              onChange={(e) =>
                change("emergencyContactRelation", e.target.value)
              }
            />
          </label>
          <label>
            Medical history
            <textarea
              value={form.medicalHistory || ""}
              onChange={(e) => change("medicalHistory", e.target.value)}
            />
          </label>
          <label>
            Allergies
            <textarea
              value={form.allergies || ""}
              onChange={(e) => change("allergies", e.target.value)}
            />
          </label>
          <label>
            Current medications
            <textarea
              value={form.currentMedications || ""}
              onChange={(e) => change("currentMedications", e.target.value)}
            />
          </label>
        </div>
      </details>
      <div className="patient-form-actions">
        <button className="primary-button" type="submit" disabled={submitting}>
          {submitting
            ? "Saving…"
            : selectedPatient
              ? "Save changes"
              : "Save patient"}
        </button>
        <button
          className="secondary-button"
          type="button"
          onClick={onCancelEdit}
          disabled={submitting}
        >
          Cancel
        </button>
      </div>
    </form>
  );
}
