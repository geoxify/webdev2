// Public browser runtime configuration.
// Contains NO database passwords, API tokens, or server secrets.
window.APP_CONFIG = (() => {
  const isSpringSameOrigin =
    window.location.protocol.startsWith("http") && window.location.port === "8080";

  return {
    API_BASE: isSpringSameOrigin ? "" : "http://localhost:8080"
  };
})();
