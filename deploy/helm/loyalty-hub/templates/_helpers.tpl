{{/* Labels de um componente. Uso: include "loyalty.labels" (dict "root" $ "name" "bff") */}}
{{- define "loyalty.selector" -}}
app.kubernetes.io/name: {{ .name }}
app.kubernetes.io/instance: {{ .root.Release.Name }}
{{- end }}

{{- define "loyalty.labels" -}}
{{ include "loyalty.selector" . }}
app.kubernetes.io/part-of: loyalty-hub
app.kubernetes.io/version: {{ .root.Chart.AppVersion | quote }}
app.kubernetes.io/managed-by: {{ .root.Release.Service }}
helm.sh/chart: {{ .root.Chart.Name }}-{{ .root.Chart.Version }}
{{- end }}

{{- define "loyalty.secretName" -}}
{{ .Values.secrets.existingSecret | default (printf "%s-secrets" .Release.Name) }}
{{- end }}

{{- define "loyalty.image" -}}
image: "{{ .root.Values.image.prefix }}{{ .name }}:{{ .root.Values.image.tag }}"
imagePullPolicy: {{ .root.Values.image.pullPolicy }}
{{- end }}

{{/* Configuração comum dos pods da aplicação: sem root e sem token da API do Kubernetes */}}
{{- define "loyalty.podDefaults" -}}
automountServiceAccountToken: false
# Sem isto o Service "rabbitmq" criaria RABBITMQ_PORT=tcp://... e sobrescreveria a configuração
enableServiceLinks: false
{{- with .Values.image.pullSecrets }}
imagePullSecrets: {{- toYaml . | nindent 2 }}
{{- end }}
securityContext:
  runAsNonRoot: true
  seccompProfile: { type: RuntimeDefault }
{{- end }}

{{- define "loyalty.containerSecurity" -}}
# Tempo para o Service parar de mandar tráfego antes do desligamento
lifecycle:
  preStop:
    sleep: { seconds: 5 }
securityContext:
  allowPrivilegeEscalation: false
  readOnlyRootFilesystem: true
  capabilities: { drop: [ALL] }
{{- end }}

{{/* Espalha as réplicas entre nós */}}
{{- define "loyalty.spread" -}}
topologySpreadConstraints:
  - maxSkew: 1
    topologyKey: kubernetes.io/hostname
    whenUnsatisfiable: ScheduleAnyway
    labelSelector:
      matchLabels: {{- include "loyalty.selector" . | nindent 8 }}
{{- end }}

{{- define "loyalty.oauthEnv" -}}
- name: OAUTH2_ISSUER_URI
  value: {{ required "oauth2.issuer é obrigatório" .Values.oauth2.issuer | quote }}
- name: OAUTH2_JWK_SET_URI
  value: {{ required "oauth2.jwksUri é obrigatório" .Values.oauth2.jwksUri | quote }}
{{- end }}

{{- define "loyalty.serviceUrls" -}}
- { name: ACCRUAL_URL, value: "http://accrual-service:8081" }
- { name: LEDGER_URL, value: "http://ledger-service:8082" }
- { name: REWARDS_URL, value: "http://rewards-service:8083" }
- { name: NOTIFICATION_URL, value: "http://notification-service:8084" }
{{- end }}

{{- define "loyalty.host" -}}
{{ (urlParse (required "todas as urls.* são obrigatórias" .)).host | splitList ":" | first }}
{{- end }}
