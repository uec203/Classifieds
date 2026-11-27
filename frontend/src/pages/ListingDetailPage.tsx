import React, { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { apiFetch, formatINR, timeAgo } from '../api';
import { useAuth } from '../AuthContext';

export const ListingDetailPage: React.FC = () => {
  const { id } = useParams();
  const { user, setShowAuthModal, showToast } = useAuth();
  const navigate = useNavigate();
  const [listing, setListing] = useState<any>(null);
  const [related, setRelated] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [revealedPhone, setRevealedPhone] = useState('');
  const [reportOpen, setReportOpen] = useState(false);
  const [reportReason, setReportReason] = useState('Suspected Fraud / Scam');
  const [reportDetails, setReportDetails] = useState('');

  useEffect(() => {
    setLoading(true);
    setRevealedPhone('');
    apiFetch<any>(`/api/listings/${id}`).then(res => {
      if (res.success && res.listing) {
        setListing(res.listing);
        setRelated(res.related || []);
      }
      setLoading(false);
    });
  }, [id]);

  if (loading) return <div className="container" style={{ padding: 40 }}>Loading ad details...</div>;
  if (!listing) {
    return (
      <div className="container card" style={{ padding: 40, textAlign: 'center' }}>
        <h2>Listing Not Found</h2>
        <Link to="/" className="btn btn-primary">Return Home</Link>
      </div>
    );
  }

  let images: string[] = [];
  if (listing.image_urls) {
    try { images = JSON.parse(listing.image_urls); } catch {}
  }
  if (images.length === 0 && listing.image_url) images = [listing.image_url];

  const handleRevealPhone = async () => {
    const res = await apiFetch<any>('/api/listings/reveal-phone', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ listing_id: listing.id }),
    });
    if (res.success && res.phone) {
      setRevealedPhone(res.phone);
    } else {
      showToast(res.error || 'Could not reveal phone', 'error');
    }
  };

  const handleStartChat = async () => {
    if (!user) {
      setShowAuthModal(true);
      return;
    }
    const res = await apiFetch<any>('/api/chat/start', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ listing_id: listing.id }),
    });
    if (res.success && res.conversation_id) {
      navigate(`/inbox?c=${res.conversation_id}`);
    } else {
      showToast(res.error || 'Could not start chat', 'error');
    }
  };

  const handleSubmitReport = async (e: React.FormEvent) => {
    e.preventDefault();
    const res = await apiFetch<any>('/api/listings/report', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ listing_id: listing.id, reason: reportReason, details: reportDetails }),
    });
    if (res.success) {
      setReportOpen(false);
      showToast('Report submitted. Thank you for keeping ReMart AI safe.', 'success');
    } else {
      showToast(res.error || 'Failed to submit report', 'error');
    }
  };

  return (
    <div className="container">
      <div style={{ marginBottom: 14, fontSize: 13, color: 'var(--text-muted)' }}>
        <Link to="/">Home</Link> &rsaquo; {listing.category || 'Classifieds'} &rsaquo; {listing.title}
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: 24 }}>
        <div className="card" style={{ padding: 16 }}>
          <img
            src={images[0] || 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?auto=format&fit=crop&w=800&q=80'}
            alt={listing.title}
            style={{ width: '100%', maxHeight: 420, objectFit: 'cover', borderRadius: 10 }}
          />
          {images.length > 1 && (
            <div style={{ display: 'flex', gap: 8, marginTop: 10, overflowX: 'auto' }}>
              {images.map((img, i) => (
                <img key={i} src={img} alt="" style={{ width: 72, height: 72, objectFit: 'cover', borderRadius: 8, border: '1px solid var(--border)' }} />
              ))}
            </div>
          )}
        </div>

        <div className="card" style={{ padding: 22, display: 'flex', flexDirection: 'column', gap: 14 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 10 }}>
            <h1 style={{ margin: 0, fontSize: 22 }}>{listing.title}</h1>
            <span className="listing-price" style={{ fontSize: 24 }}>{formatINR(listing.price)}</span>
          </div>

          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            {listing.is_permanent ? (
              <span className="pill pill-verified">✓ Verified Permanent Active</span>
            ) : (
              <span className="pill pill-guest">⏳ Guest Ad (Auto-deletes in {listing.remaining_days ?? 10} days)</span>
            )}
            <span className="pill">📍 {listing.area ? `${listing.area}, ` : ''}{listing.city}, {listing.state} ({listing.pincode})</span>
          </div>

          <p style={{ margin: 0, color: 'var(--text-sub)', whiteSpace: 'pre-line' }}>{listing.description}</p>

          <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>
            Posted by <strong>{listing.seller_name}</strong> &bull; {timeAgo(listing.created_at)}
          </div>

          <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', marginTop: 8 }}>
            {!listing.hide_phone && (
              revealedPhone ? (
                <a href={`tel:${revealedPhone}`} className="btn btn-primary">📞 Call {revealedPhone}</a>
              ) : (
                <button className="btn btn-primary" onClick={handleRevealPhone}>📞 Reveal Seller Phone</button>
              )
            )}
            <button className="btn" onClick={handleStartChat}>💬 Chat with Seller</button>
            <button className="btn btn-danger btn-sm" onClick={() => setReportOpen(o => !o)}>🚩 Report Ad</button>
          </div>

          {reportOpen && (
            <form onSubmit={handleSubmitReport} style={{ padding: 14, borderRadius: 10, background: 'var(--surface-alt)', marginTop: 8 }}>
              <div className="form-group">
                <label className="form-label">Reason</label>
                <select className="form-control" value={reportReason} onChange={e => setReportReason(e.target.value)}>
                  <option>Suspected Fraud / Scam</option>
                  <option>Prohibited Item</option>
                  <option>Duplicate or Spam</option>
                  <option>Wrong Category / Price</option>
                </select>
              </div>
              <div className="form-group">
                <label className="form-label">Details (Optional)</label>
                <input className="form-control" value={reportDetails} onChange={e => setReportDetails(e.target.value)} />
              </div>
              <button type="submit" className="btn btn-danger btn-sm">Submit Report</button>
            </form>
          )}
        </div>
      </div>

      {related.length > 0 && (
        <section style={{ marginTop: 32 }}>
          <h2 style={{ fontSize: 19, marginBottom: 14 }}>Similar Listings</h2>
          <div className="listings-grid">
            {related.map(r => (
              <Link key={r.id} to={`/listing/${r.id}`} className="listing-card">
                <div className="listing-thumb">
                  <img src={r.image_url || 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?auto=format&fit=crop&w=600&q=80'} alt={r.title} />
                </div>
                <div className="listing-body">
                  <span className="listing-price">{formatINR(r.price)}</span>
                  <h3 className="listing-title">{r.title}</h3>
                  <div className="listing-meta"><span>{r.city}</span><span>{timeAgo(r.created_at)}</span></div>
                </div>
              </Link>
            ))}
          </div>
        </section>
      )}
    </div>
  );
};
