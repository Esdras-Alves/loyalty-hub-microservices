export default {
  extends: ['@commitlint/config-conventional'],
  rules: {
    // Descrições em português com nomes próprios (Keycloak, API Gateway) e listas longas
    'subject-case': [0],
    'body-max-line-length': [0],
    'footer-max-line-length': [0],
  },
};
