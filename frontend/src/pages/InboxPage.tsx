import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { apiFetch, formatINR, timeAgo } from '../api';
import { useAuth } from '../AuthContext';

export const InboxPage: React.FC = () => {
  const { user, setShowAuthModal, showToast } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const [convs, setConvs] = useState<any[]>([]);
  const [messages, setMessages] = useState<any[]>([]);
  const [text, setText] = useState('');
  const activeId = searchParams.get('c') || '';

  const loadInbox = async () => {
    const res = await apiFetch<any>('/api/chat/inbox');
    if (res.success) setConvs(res.conversations || []);
  };

  const loadMessages = async (cid: string) => {
    if (!cid) return;
    const res = await apiFetch<any>(`/api/chat/messages?conversation_id=${encodeURIComponent(cid)}`);
    if (res.success) setMessages(res.messages || []);
  };

  useEffect(() => {
    if (user) loadInbox();
  }, [user]);

  useEffect(() => {
    if (user && activeId) loadMessages(activeId);
  }, [user, activeId]);

  if (!user) {
    return (
      <div className="container card" style={{ padding: 40, textAlign: 'center', maxWidth: 500 }}>
        <h2>Sign In to Access Chat</h2>
        <button className="btn btn-primary" onClick={() => setShowAuthModal(true)}>Sign In</button>
      </div>
    );
  }

  const handleSend = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!text.trim() || !activeId) return;
    const res = await apiFetch<any>('/api/chat/messages', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ conversation_id: activeId, text }),
    });
    if (res.success) {
      setText('');
      loadMessages(activeId);
      loadInbox();
    } else {
      showToast(res.error || 'Could not send message', 'error');
    }
  };

  return (
    <div className="container">
      <h1 style={{ margin: '0 0 16px', fontSize: 24 }}>Messages</h1>
      <div style={{ display: 'grid', gridTemplateColumns: 'minmax(240px, 320px) 1fr', gap: 16, minHeight: 460 }}>
        <div className="card" style={{ padding: 10, overflowY: 'auto' }}>
          {convs.length === 0 ? (
            <p style={{ padding: 14, color: 'var(--text-muted)' }}>No conversations yet.</p>
          ) : (
            convs.map(c => (
              <div
                key={c.id}
                onClick={() => setSearchParams({ c: c.id })}
                style={{
                  padding: 12, borderRadius: 10, cursor: 'pointer', marginBottom: 6,
                  background: activeId === c.id ? 'var(--brand-light)' : 'transparent',
                  border: '1px solid var(--border)'
                }}
              >
                <div style={{ fontWeight: 700, fontSize: 14 }}>{c.listing_title}</div>
                <div style={{ fontSize: 12, color: 'var(--brand)', fontWeight: 700 }}>{formatINR(c.listing_price)}</div>
                <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 4 }}>{c.last_message || 'Start chatting...'}</div>
              </div>
            ))
          )}
        </div>

        <div className="card" style={{ display: 'flex', flexDirection: 'column', padding: 16 }}>
          {!activeId ? (
            <div style={{ margin: 'auto', color: 'var(--text-muted)' }}>Select a conversation to view messages.</div>
          ) : (
            <>
              <div style={{ flex: 1, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 10, marginBottom: 14 }}>
                {messages.map(m => {
                  const mine = m.sender_id === user.id;
                  return (
                    <div key={m.id} style={{
                      alignSelf: mine ? 'flex-end' : 'flex-start',
                      background: mine ? 'var(--brand)' : 'var(--surface-alt)',
                      color: mine ? '#FFF' : 'var(--text-main)',
                      padding: '8px 14px', borderRadius: 12, maxWidth: '75%'
                    }}>
                      <div style={{ fontSize: 14 }}>{m.text}</div>
                      <div style={{ fontSize: 10, opacity: 0.75, marginTop: 2 }}>{timeAgo(m.created_at)}</div>
                    </div>
                  );
                })}
              </div>
              <form onSubmit={handleSend} style={{ display: 'flex', gap: 8 }}>
                <input className="form-control" placeholder="Type a message..." value={text} onChange={e => setText(e.target.value)} />
                <button type="submit" className="btn btn-primary">Send</button>
              </form>
            </>
          )}
        </div>
      </div>
    </div>
  );
};
