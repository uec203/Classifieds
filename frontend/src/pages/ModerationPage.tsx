import React, { useState } from 'react';
import { apiFetch, formatINR } from '../api';
import { useAuth } from '../AuthContext';

export const ModerationPage: React.FC = () => {
  const { showToast } = useAuth();
  const [adminKey, setAdminKey] = useState(() => sessionStorage.getItem('rh_admin_key') || '');
  const [unlocked, setUnlocked] = useState(false);
  const [listings, setListings] = useState<any[]>([]);
  const [reports, setReports] = useState<any[]>([]);

  const loadData = async (key: string) => {
    const [lRes, rRes] = await Promise.all([
      apiFetch<any>('/api/moderation/list', { headers: { 'x-admin-key': key } }),
      apiFetch<any>('/api/moderation/reports', { headers: { 'x-admin-key': key } }),
    ]);
    if (lRes.success) {
      sessionStorage.setItem('rh_admin_key', key);
      setUnlocked(true);
      setListings(lRes.listings || []);
      setReports(rRes.reports || []);
    } else {
      showToast(lRes.error || 'Invalid Admin Key', 'error');
    }
  };

  const handleAction = async (id: number, action: string) => {
    const res = await apiFetch<any>('/api/moderation/action', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'x-admin-key': adminKey },
      body: JSON.stringify({ id, action }),
    });
    if (res.success) {
      showToast(`Listing #${id} -> ${res.status}`, 'success');
      loadData(adminKey);
    }
  };

  const handleAiInspect = async (id: number) => {
    const res = await apiFetch<any>('/api/moderation/inspect', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'x-admin-key': adminKey },
      body: JSON.stringify({ id }),
    });
    if (res.success && res.verdict) {
      alert(`AI Verdict: ${res.verdict.status}\nReasons: ${(res.verdict.reasons || []).join(', ') || 'None'}\nTier: ${res.verdict.tier_used}`);
    }
  };

  if (!unlocked) {
    return (
      <div className="container card" style={{ maxWidth: 440, padding: 26 }}>
        <h1 style={{ marginTop: 0, fontSize: 22 }}>Admin Moderation Portal</h1>
        <p style={{ fontSize: 13, color: 'var(--text-muted)' }}>Default local key: <code>poco-admin-2026</code></p>
        <div className="form-group">
          <label className="form-label">Admin Key</label>
          <input className="form-control" type="password" value={adminKey} onChange={e => setAdminKey(e.target.value)} />
        </div>
        <button className="btn btn-primary" style={{ width: '100%' }} onClick={() => loadData(adminKey)}>Unlock Portal</button>
      </div>
    );
  }

  return (
    <div className="container">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 18 }}>
        <h1 style={{ margin: 0, fontSize: 24 }}>Moderation &amp; Reports</h1>
        <button className="btn btn-sm" onClick={() => loadData(adminKey)}>🔄 Refresh</button>
      </div>

      <div className="card" style={{ padding: 18, marginBottom: 24, overflowX: 'auto' }}>
        <h2 style={{ marginTop: 0, fontSize: 18 }}>All Listings ({listings.length})</h2>
        <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: 13 }}>
          <thead>
            <tr style={{ textAlign: 'left', borderBottom: '1px solid var(--border)' }}>
              <th style={{ padding: 8 }}>ID</th>
              <th style={{ padding: 8 }}>Title</th>
              <th style={{ padding: 8 }}>Price</th>
              <th style={{ padding: 8 }}>Status</th>
              <th style={{ padding: 8 }}>Actions</th>
            </tr>
          </thead>
          <tbody>
            {listings.map(l => (
              <tr key={l.id} style={{ borderBottom: '1px solid var(--border)' }}>
                <td style={{ padding: 8 }}>#{l.id}</td>
                <td style={{ padding: 8 }}>{l.title}</td>
                <td style={{ padding: 8 }}>{formatINR(l.price)}</td>
                <td style={{ padding: 8 }}><strong>{l.status}</strong></td>
                <td style={{ padding: 8, display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                  <button className="btn btn-sm" onClick={() => handleAiInspect(l.id)}>🤖 AI Check</button>
                  <button className="btn btn-sm" onClick={() => handleAction(l.id, 'APPROVE')}>✅ Approve</button>
                  <button className="btn btn-danger btn-sm" onClick={() => handleAction(l.id, 'REJECT')}>🚫 Reject</button>
                  <button className="btn btn-danger btn-sm" onClick={() => handleAction(l.id, 'DELETE')}>🗑️ Delete</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card" style={{ padding: 18 }}>
        <h2 style={{ marginTop: 0, fontSize: 18 }}>User Reports ({reports.length})</h2>
        {reports.length === 0 ? <p style={{ color: 'var(--text-muted)' }}>No reports filed.</p> : (
          reports.map(r => (
            <div key={r.id} style={{ padding: 10, borderBottom: '1px solid var(--border)' }}>
              <strong>Listing #{r.listing_id} ({r.listing_title})</strong> — {r.reason} {r.details ? `(${r.details})` : ''}
            </div>
          ))
        )}
      </div>
    </div>
  );
};
