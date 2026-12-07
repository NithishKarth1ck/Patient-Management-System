"use client";

import { useState, useRef } from "react";
import Link from "next/link";
import { apiRequest } from "@/lib/patientAPI";
import ReCaptcha from "react-google-recaptcha";

export default function RegisterPage() {
  const [firstName, setFirstName] = useState("");
  const [lastName, setLastName] = useState("");
  const [gender, setGender] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [captchaToken, setCaptchaToken] = useState(null);
  const captchaRef = useRef(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  async function handleSubmit(event) {
    event.preventDefault();
    if (!captchaToken) {
      setError("Please complete the CAPTCHA verification.");
      return;
    }
    setLoading(true);
    setError("");
    setSuccess("");
    try {
      const response = await apiRequest(
        `${process.env.NEXT_PUBLIC_API_BASE_URL}/auth/register`,
        {
          method: "POST",
          body: {
            firstName: firstName.trim(),
            lastName: lastName.trim(),
            gender: gender || null,
            email: email.trim(),
            password,
            captchaToken
          },
        }
      );
      setSuccess(response?.message || "Account created successfully. Please log in.");
      setFirstName("");
      setLastName("");
      setGender("");
      setEmail("");
      setPassword("");
      setCaptchaToken(null);
      captchaRef.current?.reset();
    } catch (err) {
      setError(err.message || "Registration failed. Please try again.");
      setCaptchaToken(null);
      captchaRef.current?.reset();
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="auth-container">
      <div className="auth-form">
        <h1>Create an Account</h1>
        <form className="auth-fields" onSubmit={handleSubmit}>
          <div>
            <label htmlFor="firstName">First name</label>
            <input id="firstName" type="text" maxLength={100} value={firstName}
              onChange={(event) => setFirstName(event.target.value)} required />
          </div>
          <div>
            <label htmlFor="lastName">Last name</label>
            <input id="lastName" type="text" maxLength={100} value={lastName}
              onChange={(event) => setLastName(event.target.value)} required />
          </div>
          <div>
            <label htmlFor="gender">Gender (optional)</label>
            <select id="gender" value={gender} onChange={(event) => setGender(event.target.value)}>
              <option value="">Prefer not to say</option>
              <option value="FEMALE">Female</option>
              <option value="MALE">Male</option>
              <option value="NON_BINARY">Non-binary</option>
              <option value="OTHER">Other</option>
            </select>
          </div>
          <div>
            <label htmlFor="email">Email</label>
            <input id="email" type="email" value={email}
              onChange={(event) => setEmail(event.target.value)} required />
          </div>
          <div>
            <label htmlFor="password">Password</label>
            <input id="password" type="password" minLength={8} value={password}
              onChange={(event) => setPassword(event.target.value)} required />
          </div>
          <ReCaptcha ref={captchaRef}
            sitekey={process.env.NEXT_PUBLIC_RECAPTCHA_SITE_KEY}
            onChange={(token) => setCaptchaToken(token)} />
          <button type="submit" disabled={loading}>
            {loading ? "Creating Account..." : "Register"}
          </button>
          {error && <p role="alert">{error}</p>}
          {success && <p role="status">{success}</p>}
        </form>
        <p>Already have an account? <Link href="/login">Log in</Link></p>
      </div>
    </main>
  );
}