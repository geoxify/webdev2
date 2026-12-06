// Public browser runtime configuration.
// Contains NO database passwords, API tokens, or server secrets.
window.APP_CONFIG = (() => {
  if (typeof window.__APP_API_BASE__ === "string") {
    return { API_BASE: window.__APP_API_BASE__ };
  }

  // Standalone static dev servers use separate origins and target the local Spring Boot backend.
  // Any HTTP/HTTPS origin served by Spring Boot (8080, 8081, reverse-proxy 80/443) uses same-origin "".
  const devStaticPorts = new Set(["3000", "5500", "5173"]);
  const isHttpOrigin = window.location.protocol === "http:" || window.location.protocol === "https:";
  const isSeparateStaticDevServer = isHttpOrigin && devStaticPorts.has(window.location.port);
  const isSameOriginHosted = isHttpOrigin && !isSeparateStaticDevServer;

  return {
    API_BASE: isSameOriginHosted ? "" : "http://localhost:8080"
  };
})();
