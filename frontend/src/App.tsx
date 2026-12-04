import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';

type User = { username: string; admin: boolean };
type CsrfToken = { headerName: string; token: string };
type RadicaleResult = { connected: boolean; message: string };
type Session = 'checking' | 'signed-out' | 'signed-in' | 'unavailable';

function App() {
  const [session, setSession] = useState<Session>('checking');
  const [user, setUser] = useState<User | null>(null);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [message, setMessage] = useState('');
  const [radicale, setRadicale] = useState('Not checked');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    const controller = new AbortController();

    fetch('/api/me', { signal: controller.signal })
      .then(async (response) => {
        if (response.status === 401) {
          setSession('signed-out');
          return;
        }

        if (!response.ok) throw new Error('Session check failed');
        const result: unknown = await response.json();
        if (!isUser(result)) throw new Error('Invalid session response');

        setUser(result);
        setSession('signed-in');
      })
      .catch(() => {
        if (!controller.signal.aborted) setSession('unavailable');
      });

    return () => controller.abort();
  }, []);

  async function signIn(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setMessage('');
    const submittedPassword = password;
    setPassword('');

    try {
      const csrf = await getCsrfToken();
      const response = await fetch('/api/login', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          [csrf.headerName]: csrf.token,
        },
        body: new URLSearchParams({ username, password: submittedPassword }),
      });

      if (response.status === 401) {
        setMessage('Username or password is incorrect.');
        return;
      }

      if (!response.ok) throw new Error('Sign-in failed');

      const userResponse = await fetch('/api/me');
      if (!userResponse.ok) throw new Error('Session check failed');
      const result: unknown = await userResponse.json();
      if (!isUser(result)) throw new Error('Invalid session response');

      setUser(result);
      setSession('signed-in');
    } catch {
      setMessage('Could not sign in. Check that the backend is running and try again.');
    } finally {
      setBusy(false);
    }
  }

  async function signOut() {
    setBusy(true);
    setMessage('');

    try {
      const csrf = await getCsrfToken();
      const response = await fetch('/api/logout', {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
      });

      if (!response.ok) throw new Error('Sign-out failed');

      setUser(null);
      setRadicale('Not checked');
      setSession('signed-out');
    } catch {
      setMessage('Could not sign out. Check that the backend is running and try again.');
    } finally {
      setBusy(false);
    }
  }

  async function checkRadicale() {
    setBusy(true);
    setMessage('');

    try {
      const response = await fetch('/api/radicale/status');
      if (response.status === 401) {
        setUser(null);
        setSession('signed-out');
        setMessage('Your session expired. Please sign in again.');
        return;
      }

      const result: unknown = await response.json();
      if (!isRadicaleResult(result)) throw new Error('Invalid Radicale status response');
      setRadicale(result.message);
    } catch {
      setMessage('Could not check Radicale. Make sure the backend is running.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <main>
      <h1>Lists</h1>
      {session === 'checking' && <p>Checking your session…</p>}
      {session === 'unavailable' && (
        <p role="alert">Cannot reach the backend. Start it and reload this page.</p>
      )}
      {session === 'signed-out' && (
        <section aria-labelledby="sign-in-heading">
          <h2 id="sign-in-heading">Sign in</h2>
          <form onSubmit={signIn}>
            <label htmlFor="username">Username</label>
            <input id="username" name="username" autoComplete="username" required
              value={username} onChange={(event) => setUsername(event.target.value)} />
            <label htmlFor="password">Password</label>
            <input id="password" name="password" type="password" autoComplete="current-password" required
              value={password} onChange={(event) => setPassword(event.target.value)} />
            <button type="submit" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
          </form>
        </section>
      )}
      {session === 'signed-in' && user && (
        <section aria-labelledby="status-heading">
          <h2 id="status-heading">Connection status</h2>
          <p>Signed in as <strong>{user.username}</strong>.</p>
          <p aria-live="polite">Radicale: {radicale}</p>
          <div className="actions">
            <button type="button" onClick={checkRadicale} disabled={busy}>Check Radicale</button>
            <button type="button" onClick={signOut} disabled={busy}>Sign out</button>
          </div>
        </section>
      )}
      {message && <p role="alert">{message}</p>}
    </main>
  );
}

async function getCsrfToken(): Promise<CsrfToken> {
  const response = await fetch('/api/csrf');
  if (!response.ok) throw new Error('CSRF token request failed');
  const result: unknown = await response.json();

  if (typeof result !== 'object' || result === null
      || !('headerName' in result) || typeof result.headerName !== 'string'
      || !('token' in result) || typeof result.token !== 'string') {
    throw new Error('Invalid CSRF token response');
  }

  return { headerName: result.headerName, token: result.token };
}

function isUser(value: unknown): value is User {
  return typeof value === 'object' && value !== null
    && 'username' in value && typeof value.username === 'string'
    && 'admin' in value && typeof value.admin === 'boolean';
}

function isRadicaleResult(value: unknown): value is RadicaleResult {
  return typeof value === 'object' && value !== null
    && 'connected' in value && typeof value.connected === 'boolean'
    && 'message' in value && typeof value.message === 'string';
}

export default App;
