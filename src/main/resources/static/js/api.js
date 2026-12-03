/*
 * HallMess shared frontend helper. Plain script, no modules:
 *   <script src="/js/api.js"></script>
 *
 * localStorage keys:
 *   hallmess_token  the raw JWT (no "Bearer " prefix)
 *   hallmess_user   JSON of the logged-in user: {id, fullName, email, enabled, roles}
 *
 * Functions: apiFetch, saveSession, getToken, getUser, hasRole, homePageFor, logout
 */

var HALLMESS_TOKEN_KEY = 'hallmess_token';
var HALLMESS_USER_KEY = 'hallmess_user';
var HALLMESS_LOGIN_PAGE = '/login.html';
// These two calls must never carry a token: an old or invalid token would be rejected with 401.
var HALLMESS_PUBLIC_PATHS = ['/api/auth/login', '/api/auth/register'];

function getToken() {
  try {
    return localStorage.getItem(HALLMESS_TOKEN_KEY);
  } catch (e) {
    return null;
  }
}

function getUser() {
  try {
    var raw = localStorage.getItem(HALLMESS_USER_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch (e) {
    return null;
  }
}

function hasRole(role) {
  var user = getUser();
  return !!(user && Array.isArray(user.roles) && user.roles.indexOf(role) !== -1);
}

/** The first page a logged-in user should see, by role. Returns null if the user has no role with a web page. */
function homePageFor(user) {
  var roles = user && Array.isArray(user.roles) ? user.roles : [];
  if (roles.indexOf('ROLE_ADMIN') !== -1) {
    return '/admin-users.html';
  }
  if (roles.indexOf('ROLE_MANAGER') !== -1) {
    return '/dashboard.html';
  }
  if (roles.indexOf('ROLE_STAFF') !== -1) {
    return '/scan.html';
  }
  if (roles.indexOf('ROLE_RESIDENT') !== -1) {
    return '/token.html';
  }
  return null;
}

/** Call with the body returned by POST /api/auth/login to keep the user logged in. */
function saveSession(authResponse) {
  localStorage.setItem(HALLMESS_TOKEN_KEY, authResponse.accessToken);
  localStorage.setItem(HALLMESS_USER_KEY, JSON.stringify(authResponse.user));
}

function clearSession() {
  try {
    localStorage.removeItem(HALLMESS_TOKEN_KEY);
    localStorage.removeItem(HALLMESS_USER_KEY);
  } catch (e) {
    // storage unavailable: nothing to clear
  }
}

function goToLogin() {
  if (window.location.pathname !== HALLMESS_LOGIN_PAGE) {
    window.location.href = HALLMESS_LOGIN_PAGE;
  }
}

/** Tells the server to blacklist the token (best effort), then clears the session and shows the login page. */
async function logout() {
  var token = getToken();
  if (token) {
    try {
      await fetch('/api/auth/logout', {
        method: 'POST',
        headers: { Authorization: 'Bearer ' + token }
      });
    } catch (e) {
      // offline or server down: still log out locally
    }
  }
  clearSession();
  goToLogin();
}

function buildError(status, body, fallback) {
  var message = body && typeof body === 'object' && body.message ? body.message : fallback;
  var error = new Error(message);
  error.status = status;
  error.body = body;
  return error;
}

/**
 * apiFetch(path, options)
 *   options.method   default 'GET'
 *   options.body     a plain object or array is sent as JSON; a string or FormData is sent as is
 *   options.headers  extra headers
 *   options.raw      true: resolve with the fetch Response (for example a QR PNG, read it with response.blob())
 * Resolves with the parsed JSON body, or null for 204 No Content.
 * Rejects with an Error that has .status and .message (taken from the ApiError body) and .body.
 * A 401 on any call except login and register clears the session and redirects to the login page.
 */
async function apiFetch(path, options) {
  options = options || {};
  var isPublic = HALLMESS_PUBLIC_PATHS.indexOf(path) !== -1;
  var headers = Object.assign({}, options.headers || {});
  var body = options.body;

  if (body !== undefined && body !== null && typeof body === 'object' && !(body instanceof FormData)) {
    body = JSON.stringify(body);
    if (!headers['Content-Type']) {
      headers['Content-Type'] = 'application/json';
    }
  }

  var token = getToken();
  if (token && !isPublic) {
    headers['Authorization'] = 'Bearer ' + token;
  }

  var response;
  try {
    response = await fetch(path, {
      method: options.method || 'GET',
      headers: headers,
      body: body
    });
  } catch (e) {
    throw buildError(0, null, 'Cannot reach the server. Check your connection and try again.');
  }

  if (response.status === 401 && !isPublic) {
    clearSession();
    goToLogin();
  }

  if (!response.ok) {
    var errorBody = null;
    try {
      errorBody = await response.json();
    } catch (e) {
      // the error response had no JSON body
    }
    throw buildError(response.status, errorBody, 'Request failed with status ' + response.status);
  }

  if (options.raw) {
    return response;
  }
  if (response.status === 204) {
    return null;
  }
  var text = await response.text();
  if (!text) {
    return null;
  }
  try {
    return JSON.parse(text);
  } catch (e) {
    return text;
  }
}
