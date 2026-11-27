import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch, formatINR, timeAgo } from '../api';
import { useAuth } from '../AuthContext';

export const MyAdsPage: React.FC = () => {
  const { user, setShowAuthModal, showToast } = useAuth();
  const [listings, setListings] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [editing, setEditing] = useState<any | null>(null);
  const [editTitle, setEditTitle] = useState('');
  const [editPrice, setEditPrice] = useState('');
  const [editDesc, setEditDesc] = useState('');

  const loadAds = async () => {
    setLoading(true);
    const res = await apiFetch<any>('/api/my-ads');
    setListings(res.listings || []);
    setLoading(false);
  };

  useEffect(() => {
    if (user) loadAds();
    else setLoading(false);
  }, [user]);

  if (!user) {
    return (
      <div className="container card" style={{ padding: 40, textAlign: 'center', maxWidth: 520 }}>
        <h2>Sign In to Manage Your Ads</h2>
        <p style={{ color: 'var(--text-muted)' }}>View, edit, or delete your posted listings anytime.</p>
        <button className="btn btn-primary" onClick={() => setShowAuthModal(true)}>Sign In</button>
      </div>
    );
  }

  const handleDelete = async (id: number) => {
    if (!confirm('Are you sure you want to delete this ad?')) return;
    const res = await apiFetch<any>('/api/listings/delete', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ id }),
    });
    if (res.success) {
      showToast('Ad deleted.', 'success');
      loadAds();
    } else {
      showToast(res.error || 'Could not delete ad', 'error');
    }
  };

  const handleSaveEdit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editing) return;
    const res = await apiFetch<any>('/api/listings/edit', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ id: editing.id, title: editTitle, price: Number(editPrice), description: editDesc }),
    });
    if (res.success) {
      setEditing(null);
      showToast('Listing updated!', 'success');
      loadAds();
    } else {
      showToast(res.error || 'Update failed', 'error');
    }
  };

  return (
    <div className="container">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 18 }}>
        <h1 style={{ margin: 0, fontSize: 24 }}>My Listings ({listings.length})</h1>
        <Link to="/sell" className="btn btn-primary">+ Post New Ad</Link>
      </div>

      {editing && (
        <div className="card" style={{ padding: 20, marginBottom: 20 }}>
          <h3 style={{ marginTop: 0 }}>Edit Listing #{editing.id}</h3>
          <form onSubmit={handleSaveEdit}>
            <div className="form-group">
              <label className="form-label">Title</label>
              <input className="form-control" value={editTitle} onChange={e => setEditTitle(e.target.value)} required />
            </div>
            <div className="form-group">
              <label className="form-label">Price (INR)</label>
              <input className="form-control" type="number" value={editPrice} onChange={e => setEditPrice(e.target.value)} required />
            </div>
            <div className="form-group">
              <label className="form-label">Description</label>
              <textarea className="form-control" rows={3} value={editDesc} onChange={e => setEditDesc(e.target.value)} required />
            </div>
            <div style={{ display: 'flex', gap: 10 }}>
              <button type="submit" className="btn btn-primary btn-sm">Save Changes</button>
              <button type="button" className="btn btn-sm" onClick={() => setEditing(null)}>Cancel</button>
            </div>
          </form>
        </div>
      )}

      {loading ? (
        <p>Loading your ads...</p>
      ) : listings.length === 0 ? (
        <div className="card" style={{ padding: 36, textAlign: 'center' }}>
          <p>You have not posted any listings yet.</p>
          <Link to="/sell" className="btn btn-primary">Post Your First Ad</Link>
        </div>
      ) : (
        <div className="listings-grid">
          {listings.map(l => (
            <div key={l.id} className="listing-card">
              <div className="listing-thumb">
                <img src={l.image_url || 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?auto=format&fit=crop&w=600&q=80'} alt={l.title} />
                <div className="badge-row">
                  <span className="pill">{l.status}</span>
                </div>
              </div>
              <div className="listing-body">
                <span className="listing-price">{formatINR(l.price)}</span>
                <Link to={`/listing/${l.id}`}><h3 className="listing-title">{l.title}</h3></Link>
                <div className="listing-meta"><span>Edits: {l.edit_count}/3</span><span>{timeAgo(l.created_at)}</span></div>
                <div style={{ display: 'flex', gap: 8, marginTop: 10 }}>
                  <button
                    className="btn btn-sm"
                    style={{ flex: 1 }}
                    onClick={() => {
                      setEditing(l);
                      setEditTitle(l.title);
                      setEditPrice(String(l.price));
                      setEditDesc(l.description);
                    }}
                  >
                    ✏️ Edit
                  </button>
                  <button className="btn btn-danger btn-sm" onClick={() => handleDelete(l.id)}>🗑️ Delete</button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
