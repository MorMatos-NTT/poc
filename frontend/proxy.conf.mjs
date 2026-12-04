// Development proxy, used by `ng serve` only (not part of any build).
// Forwards only the API paths `/people` and `/people/**` (never `/app/**`) to the local backend and maps
// the `X-Dev-User` header sent by the dev-only test-user selector to HTTP Basic credentials of the backend
// Spring profile `local`. These are local test users, not real secrets. They live only in this file.
const target = 'http://localhost:8089';

const LOCAL_USERS = {
  admin: 'admin:admin123', // role OSMDbAdmin only
  registered: 'registered:registered123', // role Registered only
};

export default {
  // Only `/people` and `/people/**` (with an optional query string); never `/app/**`, never `/peoplex`.
  '^/people(/[^?]*)?(\\?.*)?$': {
    target,
    secure: false,
    configure: (proxy) => {
      proxy.on('proxyReq', (proxyReq, req) => {
        const user = String(req.headers['x-dev-user'] ?? '');
        proxyReq.removeHeader('x-dev-user');
        if (Object.hasOwn(LOCAL_USERS, user)) {
          proxyReq.setHeader('Authorization', `Basic ${Buffer.from(LOCAL_USERS[user]).toString('base64')}`);
        }
      });
      proxy.on('proxyRes', (proxyRes) => {
        // The SPA shows its own messages: keep the browser from opening its Basic-auth dialog on a 401.
        delete proxyRes.headers['www-authenticate'];
      });
    },
  },
};
