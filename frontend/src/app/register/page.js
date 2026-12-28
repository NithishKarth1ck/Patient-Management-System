"use client";

import { useState, useRef } from "react";
import Link from "next/link";
import { apiRequest } from "@/lib/patientAPI";
import ReCaptcha from "react-google-recaptcha";

const passwordRules = [
  { label: "At least 8 characters", test: (value) => value.length >= 8 },
  {
    label: "At least one lowercase letter (a-z)",
    test: (value) => /[a-z]/.test(value),
  },
  {
    label: "At least one uppercase letter (A-Z)",
    test: (value) => /[A-Z]/.test(value),
  },
  { label: "At least one number (0-9)", test: (value) => /[0-9]/.test(value) },
];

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

  const isPasswordValid = passwordRules.every((rule) => rule.test(password));

  async function handleSubmit(event) {
    event.preventDefault();

    if (!isPasswordValid) {
      setError("Please meet all password requirements before registering.");
      return;
    }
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
            captchaToken,
          },
        },
      );
      setSuccess(
        response?.message || "Account created successfully. Please log in.",
      );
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
            <input
              id="firstName"
              type="text"
              maxLength={100}
              value={firstName}
              onChange={(event) => setFirstName(event.target.value)}
              required
            />
          </div>
          <div>
            <label htmlFor="lastName">Last name</label>
            <input
              id="lastName"
              type="text"
              maxLength={100}
              value={lastName}
              onChange={(event) => setLastName(event.target.value)}
              required
            />
          </div>
          <div>
            <label htmlFor="gender">Gender (optional)</label>
            <select
              id="gender"
              value={gender}
              onChange={(event) => setGender(event.target.value)}
            >
              <option value="">Prefer not to say</option>
              <option value="FEMALE">Female</option>
              <option value="MALE">Male</option>
              <option value="NON_BINARY">Non-binary</option>
              <option value="OTHER">Other</option>
            </select>
          </div>
          <div>
            <label htmlFor="email">Email</label>
            <input
              id="email"
              type="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              required
            />
          </div>
          <div>
            <label htmlFor="password">Password</label>
            <input
              id="password"
              type="password"
              autoComplete="new-password"
              minLength={8}
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
            />
            <p>
              Use at least 8 characters, including uppercase and lowercase
              letters and a number. Special characters are allowed.
            </p>
            <ul aria-live="polite">
              {passwordRules.map((rule) => {
                const passed = rule.test(password);
                return (
                  <li key={rule.label}>
                    <span aria-hidden="true">{passed ? "✓" : "○"} </span>
                    {rule.label}
                  </li>
                );
              })}
            </ul>
          </div>
          <ReCaptcha
            ref={captchaRef}
            sitekey={process.env.NEXT_PUBLIC_RECAPTCHA_SITE_KEY}
            onChange={(token) => setCaptchaToken(token)}
          />
          <button type="submit" disabled={loading || !isPasswordValid}>
            {loading ? "Creating Account..." : "Register"}
          </button>
          {error && <p role="alert">{error}</p>}
          {success && <p role="status">{success}</p>}
        </form>
        <p>
          Already have an account? <Link href="/login">Log in</Link>
        </p>
      </div>
    </main>
  );
}
