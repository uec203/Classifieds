import React, { useState } from 'react';
import { apiFetch } from '../api';
import { useAuth } from '../AuthContext';

export const AuthModal: React.FC = () => {
  const { showAuthModal, setShowAuthModal, refreshUser, showToast } = useAuth();
  const [phone, setPhone] = useState('');
  const [name, setName] = useState('');
  const [otp, setOtp] = useState('');
  const [otpSent, setOtpSent] = useState(false);
  const [demoOtp, setDemoOtp] = useState('');
  const [busy, setBusy] = useState(false);

  if (!showAuthModal) return null;

  const handleSendOtp = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    try {
      const res = await apiFetch<any>('/api/auth/send-otp', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ phone }),
      });
      if (res.success) {
        setOtpSent(true);
        if (res.demoOtp) setDemoOtp(res.demoOtp);
        showToast('OTP sent!', 'success');
      } else {
        showToast(res.error || 'Failed to send OTP', 'error');
      }
    } finally {
      setBusy(false);
    }
  };

  const handleVerifyOtp = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    try {
      const res = await apiFetch<any>('/api/auth/verify-otp', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ phone, otp, name }),
      });
      if (res.success && res.token) {
        localStorage.setItem('rh_token', res.token);
        await refreshUser();
        setShowAuthModal(false);
        showToast('Signed in successfully!', 'success');
      } else {
        showToast(res.error || 'Invalid OTP', 'error');
      }
    } finally {
      setBusy(false);
    }
  };

  return (
    <div style={{
      position: 'fixed', inset: 0, zIndex: 200, background: 'rgba(15,23,42,0.6)',
      display: 'flex', alignItems: 'center', justifyContent: 'center', padding: 16
    }}>
      <div className="card" style={{ width: '100%', maxWidth: 420, padding: 24, position: 'relative' }}>
        <button
          onClick={() => setShowAuthModal(false)}
          style={{ position: 'absolute', top: 14, right: 14, background: 'none', border: 'none', fontSize: 20, cursor: 'pointer', color: 'var(--text-muted)' }}
        >
          ✕
        </button>
        <h2 style={{ margin: '0 0 6px', fontSize: 20 }}>Sign In to ReMart AI</h2>
        <p style={{ margin: '0 0 18px', fontSize: 13, color: 'var(--text-muted)' }}>
          Unlock permanent listings, 15 ads quota, edit/delete controls, and in-app chat.
        </p>

        {!otpSent ? (
          <form onSubmit={handleSendOtp}>
            <div className="form-group">
              <label className="form-label">Your Name</label>
              <input className="form-control" placeholder="e.g. Rohit Sharma" value={name} onChange={e => setName(e.target.value)} />
            </div>
            <div className="form-group">
              <label className="form-label">10-Digit Indian Mobile Number</label>
              <input className="form-control" required placeholder="9876543210" maxLength={10} value={phone} onChange={e => setPhone(e.target.value)} />
            </div>
            <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={busy}>
              {busy ? 'Sending...' : 'Send 6-Digit OTP'}
            </button>
          </form>
        ) : (
          <form onSubmit={handleVerifyOtp}>
            {demoOtp && (
              <div style={{ padding: '10px 12px', borderRadius: 8, background: '#EFF6FF', border: '1px solid #BFDBFE', color: '#1E3A8A', fontSize: 13, marginBottom: 14 }}>
                Local Dev OTP Code: <strong>{demoOtp}</strong>
              </div>
            )}
            <div className="form-group">
              <label className="form-label">Enter 6-Digit OTP</label>
              <input className="form-control" required maxLength={6} placeholder="123456" value={otp} onChange={e => setOtp(e.target.value)} />
            </div>
            <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={busy}>
              {busy ? 'Verifying...' : 'Verify & Sign In'}
            </button>
            <button type="button" className="btn" style={{ width: '100%', marginTop: 8 }} onClick={() => setOtpSent(false)}>
              Change Number
            </button>
          </form>
        )}
      </div>
    </div>
  );
};
