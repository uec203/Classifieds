import React from 'react';
import { Link } from 'react-router-dom';

export const SafetyPage: React.FC = () => (
  <div className="container card" style={{ padding: 28, maxWidth: 820 }}>
    <h1>Safety Guidelines &amp; Zero-Scam Rules</h1>
    <ul>
      <li>Always meet in a well-lit public place during daytime to inspect items.</li>
      <li>Never send advance booking fees, QR scan payments, or courier charges before inspecting the item in person.</li>
      <li>Confirm money is credited in your bank/UPI app before handing over any item.</li>
      <li>Listers are solely responsible under Indian law for ensuring items are not stolen or prohibited.</li>
    </ul>
  </div>
);

export const TermsPage: React.FC = () => (
  <div className="container card" style={{ padding: 28, maxWidth: 820 }}>
    <h1>Terms of Service</h1>
    <p>ReMart AI operates as an online intermediary platform under Section 79 of the Indian Information Technology Act, 2000 connecting independent buyers and sellers.</p>
    <p>Prohibited listings (tobacco, vapes, weapons, live animals/pets, counterfeit goods, and adult content) are strictly banned and removed automatically.</p>
  </div>
);

export const PrivacyPage: React.FC = () => (
  <div className="container card" style={{ padding: 28, maxWidth: 820 }}>
    <h1>Privacy Policy</h1>
    <p>In compliance with the Digital Personal Data Protection Act, 2023 (DPDP Act), ReMart AI collects only consent-based approximate location (city/area) and seller contact details needed to operate local classifieds.</p>
  </div>
);

export const NotFoundPage: React.FC = () => (
  <div className="container card" style={{ padding: 48, textAlign: 'center', maxWidth: 540 }}>
    <div style={{ fontSize: 48, marginBottom: 8 }}>404</div>
    <h1 style={{ margin: '0 0 8px' }}>Page Not Available – ReMart AI</h1>
    <p style={{ color: 'var(--text-muted)', marginBottom: 20 }}>
      The page or listing you are looking for is not available or may have been removed.
    </p>
    <Link to="/" className="btn btn-primary">Return to Home Page</Link>
  </div>
);
