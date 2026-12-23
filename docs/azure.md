# Lektion 1

```bash
az login
az account show --output table

LOCATION="Poland Central"
RESOURCE_GROUP="d-rg-blog-system"
MYSQL_SERVER_NAME="d-mysql-blog-$RANDOM"

DB_ADMIN_USER="db_adm"
DB_ADMIN_PW="<DB_ADMIN_PW>"
BLOG_DB_PW="<BLOG_DB_PW>"
KC_DB_PW="<KC_DB_PW>"

az account set --subscription "Azure for Students"
az group create -n $RESOURCE_GROUP -l $LOCATION

az provider register --namespace Microsoft.DBforMySQL

az mysql flexible-server create \
    --name "$MYSQL_SERVER_NAME" \
    --resource-group "$RESOURCE_GROUP" \
    --location "$LOCATION" \
    --admin-user "$DB_ADMIN_USER" \
    --admin-password "$DB_ADMIN_PW" \
    --sku-name Standard_B1ms \
    --tier Burstable \
    --storage-size 32 \
    --version 8.4 \
    --public-access 0.0.0.0

az mysql flexible-server parameter set \
    --resource-group "$RESOURCE_GROUP" \
    --server-name "$MYSQL_SERVER_NAME" \
    --name sql_generate_invisible_primary_key \
    --value OFF
```

```json
{
  "connectionString": "mysql flexibleserverdb --host d-mysql-blog-28576.mysql.database.azure.com --user db_adm --password=<DB_ADMIN_PW>",
  "databaseName": "flexibleserverdb",
  "firewallName": "AllowAllAzureServicesAndResourcesWithinAzureIps_2026-12-4_17-14-44",
  "host": "d-mysql-blog-28576.mysql.database.azure.com",
  "id": "/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/providers/Microsoft.DBforMySQL/flexibleServers/d-mysql-blog-28576",
  "location": "Poland Central",
  "password": "<DB_ADMIN_PW>",
  "resourceGroup": "d-rg-blog-system",
  "skuname": "Standard_B1ms",
  "username": "db_adm",
  "version": "8.4"
}
```
```bash
mysql -h "$MYSQL_SERVER_NAME.mysql.database.azure.com" -u "$DB_ADMIN_USER" -p
```

```mysql
CREATE DATABASE blogdb;
CREATE USER 'blog_user'@'%' IDENTIFIED BY '<BLOG_DB_PW>';
GRANT ALL PRIVILEGES ON blogdb.* TO 'blog_user'@'%';

CREATE DATABASE kcdb;
CREATE USER 'kc_user'@'%' IDENTIFIED BY '<KC_DB_PW>';
GRANT ALL PRIVILEGES ON kcdb.* TO 'kc_user'@'%';
FLUSH PRIVILEGES;
\q
```

```bash
 mysql -h "$MYSQL_SERVER_NAME.mysql.database.azure.com" -u "blog_user" -p
```
```mysql
SHOW DATABASES;
```
```
+--------------------+
| Database           |
+--------------------+
| blogdb             |
| information_schema |
| performance_schema |
+--------------------+
```

```bash
 mysql -h "$MYSQL_SERVER_NAME.mysql.database.azure.com" -u "kc_user" -p
```
```mysql
SHOW DATABASES;
```
```
+--------------------+
| Database           |
+--------------------+
| blogdb             |
| information_schema |
| performance_schema |
+--------------------+
```

> WICHTIG!
```
az mysql flexible-server stop --resource-group d-rg-blog-system --name d-mysql-blog-28576
```

# Lektion 2

```bash
az account set --subscription "Azure for Students"

LOCATION="Poland Central"
RESOURCE_GROUP="d-rg-blog-system"
MYSQL_SERVER_NAME="d-mysql-blog-28576"

LOG_ANALYTICS_WS="d-log-blog"
CONTAINERAPPS_ENV="d-ce-blog"

DB_ADMIN_USER="db_adm"
DB_ADMIN_PW="<DB_ADMIN_PW>"
BLOG_DB_PW="<BLOG_DB_PW>"
KC_DB_PW="<KC_DB_PW>"

KEYCLOAK_ADMIN="admin"
KEYCLOAK_ADMIN_PW="<KEYCLOAK_ADMIN_PW>"

# nur  einmal noetig
az extension add --name containerapp --upgrade
az provider register --namespace Microsoft.App --wait
az provider register --namespace Microsoft.OperationalInsights --wait


az monitor log-analytics workspace create \
    --resource-group "$RESOURCE_GROUP" \
    --location "$LOCATION" \
    --workspace-name "$LOG_ANALYTICS_WS"
```
```json
{
  "createdDate": "2026-12-11T16:15:37.3320097Z",
  "customerId": "<LOG_WS_CUSTOMER_ID>",
  "etag": "\"1e00a836-0000-5600-0000-6b1c21b70000\"",
  "features": {
    "enableLogAccessUsingOnlyResourcePermissions": true,
    "legacy": 0,
    "searchVersion": 1
  },
  "id": "/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/providers/Microsoft.OperationalInsights/workspaces/d-log-blog",
  "location": "polandcentral",
  "modifiedDate": "2026-12-11T16:15:51.2301659Z",
  "name": "d-log-blog",
  "provisioningState": "Succeeded",
  "publicNetworkAccessForIngestion": "Enabled",
  "publicNetworkAccessForQuery": "Enabled",
  "resourceGroup": "d-rg-blog-system",
  "retentionInDays": 30,
  "sku": {
    "lastSkuUpdate": "2026-12-11T16:15:37.3320097Z",
    "name": "PerGB2018"
  },
  "type": "Microsoft.OperationalInsights/workspaces",
  "workspaceCapping": {
    "dailyQuotaGb": -1.0,
    "dataIngestionStatus": "RespectQuota",
    "quotaNextResetTime": "2026-12-12T15:00:00Z"
  }
}    
```
```shell
LOG_WS_ID=$(az monitor log-analytics workspace show \
    --resource-group "$RESOURCE_GROUP" \
    --workspace-name "$LOG_ANALYTICS_WS" \
    --query customerId --output tsv)
    
LOG_WS_KEY=$(az monitor log-analytics workspace get-shared-keys \
    --resource-group "$RESOURCE_GROUP" \
    --workspace-name "$LOG_ANALYTICS_WS" \
    --query primarySharedKey --output tsv)
    
az containerapp env create \
    --name "$CONTAINERAPPS_ENV" \
    --resource-group "$RESOURCE_GROUP" \
    --location "$LOCATION" \
    --logs-workspace-id "$LOG_WS_ID" \
    --logs-workspace-key "$LOG_WS_KEY"    
    
```
```json
{
  "id": "/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/providers/Microsoft.App/managedEnvironments/d-ce-blog",
  "location": "Poland Central",
  "name": "d-ce-blog",
  "properties": {
    "appInsightsConfiguration": null,
    "appLogsConfiguration": {
      "destination": "log-analytics",
      "logAnalyticsConfiguration": {
        "customerId": "<LOG_WS_CUSTOMER_ID>",
        "dynamicJsonColumns": false,
        "sharedKey": null
      }
    },
    "availabilityZones": null,
    "customDomainConfiguration": {
      "certificateKeyVaultProperties": null,
      "certificatePassword": null,
      "certificateValue": null,
      "customDomainVerificationId": "D0105D48837B86888A0DB7AAB85C092B12BEED9050DAB97592B3BC1F81C70BB5",
      "dnsSuffix": null,
      "expirationDate": null,
      "subjectName": null,
      "thumbprint": null
    },
    "daprAIConnectionString": null,
    "daprAIInstrumentationKey": null,
    "daprConfiguration": {
      "version": null
    },
    "defaultDomain": "whitestone-31e69687.polandcentral.azurecontainerapps.io",
    "diskEncryptionConfiguration": null,
    "environmentMode": "Express",
    "eventStreamEndpoint": "https://polandcentral.azurecontainerapps.dev/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/managedEnvironments/d-ce-blog/eventstream",
    "infrastructureResourceGroup": null,
    "ingressConfiguration": null,
    "kedaConfiguration": {
      "version": null
    },
    "openTelemetryConfiguration": null,
    "peerAuthentication": {
      "mtls": {
        "enabled": false
      }
    },
    "peerTrafficConfiguration": {
      "encryption": {
        "enabled": false
      }
    },
    "provisioningState": "Succeeded",
    "publicNetworkAccess": "Enabled",
    "vnetConfiguration": null,
    "workloadProfiles": [
      {
        "enableFips": false,
        "name": "Consumption",
        "workloadProfileType": "Consumption"
      }
    ],
    "zoneRedundant": false
  },
  "resourceGroup": "d-rg-blog-system",
  "systemData": {
    "createdAt": "2026-12-11T16:17:11.7982579",
    "createdBy": "michael.gasser@hftm.ch",
    "createdByType": "User",
    "lastModifiedAt": "2026-12-11T16:17:11.7982579",
    "lastModifiedBy": "michael.gasser@hftm.ch",
    "lastModifiedByType": "User"
  },
  "type": "Microsoft.App/managedEnvironments"
}
```
```shell
az containerapp create \
    --name "d-ca-blog-keycloak" \
    --resource-group "$RESOURCE_GROUP" \
    --environment "$CONTAINERAPPS_ENV" \
    --image quay.io/keycloak/keycloak:24.0.5 \
    --cpu 2.0 --memory 4.0Gi \
    --min-replicas 1 --max-replicas 1 \
    --ingress external --target-port 8080 \
    --args start-dev \
    --secrets kc-db-password="$KC_DB_PW" \
    --env-vars \
        KEYCLOAK_ADMIN="$KEYCLOAK_ADMIN" \
        KEYCLOAK_ADMIN_PASSWORD="$KEYCLOAK_ADMIN_PW" \
        KC_DB=mysql \
        KC_DB_URL="jdbc:mysql://$MYSQL_SERVER_NAME.mysql.database.azure.com:3306/kcdb?useSSL=true" \
        KC_DB_USERNAME=kc_user \
        KC_DB_PASSWORD=secretref:kc-db-password \
        KC_PROXY_HEADERS=xforwarded \
        KC_HTTP_ENABLED=true \
        KC_HOSTNAME_STRICT=false
```
```json
{
  "id": "/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/providers/Microsoft.App/containerapps/d-ca-blog-keycloak",
  "location": "Poland Central",
  "name": "d-ca-blog-keycloak",
  "properties": {
    "configuration": {
      "activeRevisionsMode": "Single",
      "dapr": null,
      "identitySettings": [],
      "ingress": {
        "additionalPortMappings": null,
        "allowInsecure": false,
        "clientCertificateMode": null,
        "corsPolicy": null,
        "customDomains": null,
        "exposedPort": null,
        "external": true,
        "fqdn": "d-ca-blog-keycloak.whitestone-31e69687.polandcentral.azurecontainerapps.io",
        "ipSecurityRestrictions": null,
        "stickySessions": null,
        "targetPort": 8080,
        "targetPortHttpScheme": null,
        "traffic": null,
        "transport": "Http"
      },
      "maxInactiveRevisions": null,
      "registries": null,
      "revisionTransitionThreshold": null,
      "runtime": null,
      "secrets": [
        {
          "name": "kc-db-password"
        }
      ],
      "service": null,
      "targetLabel": null
    },
    "customDomainVerificationId": "D0105D48837B86888A0DB7AAB85C092B12BEED9050DAB97592B3BC1F81C70BB5",
    "environmentId": "/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/providers/Microsoft.App/managedEnvironments/d-ce-blog",
    "eventStreamEndpoint": "https://polandcentral.azurecontainerapps.dev/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/containerApps/d-ca-blog-keycloak/eventstream",
    "latestRevisionFqdn": "d-ca-blog-keycloak.whitestone-31e69687.polandcentral.azurecontainerapps.io",
    "latestRevisionName": "d-ca-blog-keycloak--latest",
    "managedEnvironmentId": "/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/providers/Microsoft.App/managedEnvironments/d-ce-blog",
    "outboundIpAddresses": null,
    "patchingMode": "Automatic",
    "provisioningState": "Succeeded",
    "runningStatus": "Running",
    "template": {
      "containers": [
        {
          "args": [
            "start-dev"
          ],
          "env": [
            {
              "name": "KEYCLOAK_ADMIN"
            },
            {
              "name": "KEYCLOAK_ADMIN_PASSWORD"
            },
            {
              "name": "KC_DB"
            },
            {
              "name": "KC_DB_URL"
            },
            {
              "name": "KC_DB_USERNAME"
            },
            {
              "name": "KC_DB_PASSWORD",
              "secretRef": "kc-db-password"
            },
            {
              "name": "KC_PROXY_HEADERS"
            },
            {
              "name": "KC_HTTP_ENABLED"
            },
            {
              "name": "KC_HOSTNAME_STRICT"
            }
          ],
          "image": "quay.io/keycloak/keycloak:24.0.5",
          "imageType": "ContainerImage",
          "name": "d-ca-blog-keycloak",
          "resources": {
            "cpu": 2.0,
            "ephemeralStorage": "8Gi",
            "memory": "4.0Gi"
          }
        }
      ],
      "customMetricsSettings": null,
      "initContainers": null,
      "revisionSuffix": null,
      "scale": {
        "cooldownPeriod": null,
        "maxReplicas": 1,
        "minReplicas": 1,
        "pollingInterval": null,
        "rules": null
      },
      "serviceBinds": null,
      "terminationGracePeriodSeconds": null,
      "volumes": null
    },
    "workloadProfileName": "Consumption"
  },
  "resourceGroup": "d-rg-blog-system",
  "systemData": {
    "createdAt": "2026-12-11T16:18:33.2717362",
    "createdBy": "michael.gasser@hftm.ch",
    "createdByType": "User",
    "lastModifiedAt": "2026-12-11T16:18:33.2717362",
    "lastModifiedBy": "michael.gasser@hftm.ch",
    "lastModifiedByType": "User"
  },
  "type": "Microsoft.App/containerApps"
}
```
```shell
KEYCLOAK_URL=$(az containerapp show \
    --resource-group "$RESOURCE_GROUP" \
    --name "d-ca-blog-keycloak" \
    --query properties.configuration.ingress.fqdn \
    --output tsv)
    
echo "https://$KEYCLOAK_URL"

https://d-ca-blog-keycloak.whitestone-31e69687.polandcentral.azurecontainerapps.io

az containerapp update \
    --name "d-ca-blog-keycloak" \
    --resource-group "$RESOURCE_GROUP" \
    --min-replicas 0 \
    --max-replicas 1 \
    --cpu 1.0 --memory 2.0Gi \
    --remove-env-vars KEYCLOAK_ADMIN KEYCLOAK_ADMIN_PASSWORD \
    --set-env-vars KC_HOSTNAME_URL="https://$KEYCLOAK_URL"
    
    
# wsl local
KEYCLOAK_URL="d-ca-blog-keycloak.whitestone-31e69687.polandcentral.azurecontainerapps.io"
http --form --auth 'backend-service:<OIDC_CLIENT_SECRET>' POST "https://$KEYCLOAK_URL/realms/blog/protocol/openid-connect/token" \
    username=alice \
    password=alice \
    grant_type=password
```
```shell
./mvnw package -DskipTests
GITHUB_USER="michael-hftm"

docker build --platform linux/amd64 -f src/main/docker/Dockerfile.jvm -t "ghcr.io/$GITHUB_USER/blog-backend:latest" .
docker push "ghcr.io/$GITHUB_USER/blog-backend:latest"

RESOURCE_GROUP="d-rg-blog-system"
CONTAINERAPPS_ENV="d-ce-blog"
BLOG_DB_PW='<BLOG_DB_PW>'
OIDC_SECRET='<OIDC_CLIENT_SECRET>'

MYSQL_SERVER_NAME="d-mysql-blog-28576"
KEYCLOAK_URL="d-ca-blog-keycloak.whitestone-31e69687.polandcentral.azurecontainerapps.io"

az containerapp create \
    --name "d-ca-blog-backend" \
    --resource-group "$RESOURCE_GROUP" \
    --environment "$CONTAINERAPPS_ENV" \
    --image ghcr.io/michael-hftm/blog-backend:latest \
    --cpu 0.5 --memory 1.0Gi \
    --min-replicas 0 --max-replicas 1 \
    --ingress external --target-port 8080 \
    --secrets \
        db-password="$BLOG_DB_PW" \
        oidc-client-secret="$OIDC_SECRET" \
    --env-vars \
        QUARKUS_DATASOURCE_PASSWORD=secretref:db-password \
        QUARKUS_OIDC_CREDENTIALS_SECRET=secretref:oidc-client-secret \
        QUARKUS_DATASOURCE_USERNAME=blog_user \
        QUARKUS_DATASOURCE_JDBC_URL="jdbc:mysql://$MYSQL_SERVER_NAME.mysql.database.azure.com:3306/blogdb?sslMode=REQUIRED" \
        QUARKUS_OIDC_AUTH_SERVER_URL="https://$KEYCLOAK_URL/realms/blog"
```
```json
{
  "id": "/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/providers/Microsoft.App/containerapps/d-ca-blog-backend",
  "location": "Poland Central",
  "name": "d-ca-blog-backend",
  "properties": {
    "configuration": {
      "activeRevisionsMode": "Single",
      "dapr": null,
      "identitySettings": [],
      "ingress": {
        "additionalPortMappings": null,
        "allowInsecure": false,
        "clientCertificateMode": null,
        "corsPolicy": null,
        "customDomains": null,
        "exposedPort": null,
        "external": true,
        "fqdn": "d-ca-blog-backend.whitestone-31e69687.polandcentral.azurecontainerapps.io",
        "ipSecurityRestrictions": null,
        "stickySessions": null,
        "targetPort": 8080,
        "targetPortHttpScheme": null,
        "traffic": null,
        "transport": "Http"
      },
      "maxInactiveRevisions": null,
      "registries": null,
      "revisionTransitionThreshold": null,
      "runtime": null,
      "secrets": [
        {
          "name": "db-password"
        },
        {
          "name": "oidc-client-secret"
        }
      ],
      "service": null,
      "targetLabel": null
    },
    "customDomainVerificationId": "D0105D48837B86888A0DB7AAB85C092B12BEED9050DAB97592B3BC1F81C70BB5",
    "environmentId": "/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/providers/Microsoft.App/managedEnvironments/d-ce-blog",
    "eventStreamEndpoint": "https://polandcentral.azurecontainerapps.dev/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/containerApps/d-ca-blog-backend/eventstream",
    "latestRevisionFqdn": "d-ca-blog-backend.whitestone-31e69687.polandcentral.azurecontainerapps.io",
    "latestRevisionName": "d-ca-blog-backend--latest",
    "managedEnvironmentId": "/subscriptions/<SUBSCRIPTION_ID>/resourceGroups/d-rg-blog-system/providers/Microsoft.App/managedEnvironments/d-ce-blog",
    "outboundIpAddresses": null,
    "patchingMode": "Automatic",
    "provisioningState": "Succeeded",
    "runningStatus": "Running",
    "template": {
      "containers": [
        {
          "env": [
            {
              "name": "QUARKUS_DATASOURCE_PASSWORD",
              "secretRef": "db-password"
            },
            {
              "name": "QUARKUS_OIDC_CREDENTIALS_SECRET",
              "secretRef": "oidc-client-secret"
            },
            {
              "name": "QUARKUS_DATASOURCE_USERNAME"
            },
            {
              "name": "QUARKUS_DATASOURCE_JDBC_URL"
            },
            {
              "name": "QUARKUS_OIDC_AUTH_SERVER_URL"
            }
          ],
          "image": "ghcr.io/michael-hftm/blog-backend:latest",
          "imageType": "ContainerImage",
          "name": "d-ca-blog-backend",
          "resources": {
            "cpu": 0.5,
            "ephemeralStorage": "2Gi",
            "memory": "1.0Gi"
          }
        }
      ],
      "customMetricsSettings": null,
      "initContainers": null,
      "revisionSuffix": null,
      "scale": {
        "cooldownPeriod": null,
        "maxReplicas": 1,
        "minReplicas": 0,
        "pollingInterval": null,
        "rules": [
          {
            "http": {
              "metadata": {
                "concurrentRequests": ""
              }
            },
            "name": "http-scaler"
          }
        ]
      },
      "serviceBinds": null,
      "terminationGracePeriodSeconds": null,
      "volumes": null
    },
    "workloadProfileName": "Consumption"
  },
  "resourceGroup": "d-rg-blog-system",
  "systemData": {
    "createdAt": "2026-12-11T17:18:10.3639743",
    "createdBy": "michael.gasser@hftm.ch",
    "createdByType": "User",
    "lastModifiedAt": "2026-12-11T17:18:10.3639743",
    "lastModifiedBy": "michael.gasser@hftm.ch",
    "lastModifiedByType": "User"
  },
  "type": "Microsoft.App/containerApps"
}
```
```shell
BACKEND_URL=$(az containerapp show \
    --resource-group "$RESOURCE_GROUP" \
    --name "d-ca-blog-backend" \
    --query properties.configuration.ingress.fqdn \
    --output tsv)
```
> d-ca-blog-backend.whitestone-31e69687.polandcentral.azurecontainerapps.io
> - https://d-ca-blog-backend.whitestone-31e69687.polandcentral.azurecontainerapps.io/q/health
> - https://d-ca-blog-backend.whitestone-31e69687.polandcentral.azurecontainerapps.io/blogs
> - https://d-ca-blog-backend.whitestone-31e69687.polandcentral.azurecontainerapps.io/q/swagger-ui/

```bash
# wsl local
KEYCLOAK_URL="d-ca-blog-keycloak.whitestone-31e69687.polandcentral.azurecontainerapps.io"
http --form --auth 'backend-service:<OIDC_CLIENT_SECRET>' POST "https://$KEYCLOAK_URL/realms/blog/protocol/openid-connect/token" \
    username=alice \
    password=alice \
    grant_type=password

TOKEN=<TOKEN_HIER>
BACKEND_URL='d-ca-blog-backend.whitestone-31e69687.polandcentral.azurecontainerapps.io'

http -A bearer -a $TOKEN POST "https://$BACKEND_URL/blogs" title=Hallo content=Welt
```

```bash
az mysql flexible-server stop --resource-group d-rg-blog-system --name d-mysql-blog-28576
```

# Nach Vertiefung: Aktuellen Stand deployen (Suche und Web-UI)

Bringt den Stand mit Elasticsearch und `blog-ui` nach Azure, noch **mit den heutigen Versionen**. Updates folgen
danach einzeln. Alle Befehle laufen in der **Azure Cloud Shell (Bash)**, nur
Schritt 3 (Images bauen) lokal, weil es in der Cloud Shell keinen Docker-Daemon gibt.

> **Elasticsearch ist öffentlich erreichbar, darum mit Passwort.** Die Umgebung `d-ce-blog` läuft im Modus
> *Express*. Dort erreichen sich Apps nur über ihre öffentliche URL, internes Service Discovery gibt es nicht
> ([Express overview](https://learn.microsoft.com/en-us/azure/container-apps/express-overview)).

## 1. Variablen setzen

Platzhalter `<...>` durch die echten Werte ersetzen. `ES_PW` und `UI_CLIENT_SECRET` sind neu und frei wählbar, z. B.
mit `openssl rand -hex 16` erzeugen. Die Cloud Shell trennt nach rund 20 Minuten ohne Eingabe,
dann sind die Variablen weg: diesen Schritt mit denselben Werten wiederholen.

```bash
az account set --subscription "Azure for Students"

RESOURCE_GROUP="d-rg-blog-system"
CONTAINERAPPS_ENV="d-ce-blog"
MYSQL_SERVER_NAME="d-mysql-blog-28576"
DOMAIN="whitestone-31e69687.polandcentral.azurecontainerapps.io"
KEYCLOAK_URL="d-ca-blog-keycloak.$DOMAIN"
BACKEND_URL="d-ca-blog-backend.$DOMAIN"
ES_URL="d-ca-blog-elastic.$DOMAIN"
UI_URL="d-ca-blog-ui.$DOMAIN"
IMAGE="ghcr.io/michael-hftm"

KEYCLOAK_ADMIN_PW='<KEYCLOAK_ADMIN_PW>'
ES_PW='<ES_PW>'
UI_CLIENT_SECRET='<UI_CLIENT_SECRET>'
```

## 2. MySQL starten

```bash
az mysql flexible-server start -g "$RESOURCE_GROUP" -n "$MYSQL_SERVER_NAME"
```

## 3. Images mit festen Tags pushen (lokal)

**Lokal in Git Bash im Projektordner**, Docker Desktop muss laufen.

```bash
IMAGE="ghcr.io/michael-hftm"
docker login ghcr.io -u michael-hftm   # Passwort: GitHub-Token mit write:packages

./mvnw clean package -DskipTests -Dquarkus.container-image.tag=0.1
docker push "$IMAGE/blog-backend:0.1"

docker build --platform linux/amd64 -t "$IMAGE/blog-ui:0.1" ./blog-ui
docker push "$IMAGE/blog-ui:0.1"
```

## 4. Elasticsearch deployen

Ab hier wieder in der Cloud Shell.

TLS übernimmt der Ingress, darum ist es in Elasticsearch selbst aus. `ALLOW__MMAP=false`, weil sich
`vm.max_map_count` auf einer verwalteten Plattform nicht setzen lässt.

```bash
az containerapp create \
    --name "d-ca-blog-elastic" \
    --resource-group "$RESOURCE_GROUP" \
    --environment "$CONTAINERAPPS_ENV" \
    --image docker.io/elastic/elasticsearch:9.3.2 \
    --cpu 1.0 --memory 2.0Gi \
    --min-replicas 1 --max-replicas 1 \
    --ingress external --target-port 9200 \
    --secrets elastic-password="$ES_PW" \
    --env-vars \
        ELASTIC_PASSWORD=secretref:elastic-password \
        ES_JAVA_OPTS="-Xms512m -Xmx512m" \
        ES_SETTING_DISCOVERY_TYPE=single-node \
        ES_SETTING_XPACK_SECURITY_ENABLED=true \
        ES_SETTING_XPACK_SECURITY_HTTP_SSL_ENABLED=false \
        ES_SETTING_XPACK_SECURITY_TRANSPORT_SSL_ENABLED=false \
        ES_SETTING_NODE_STORE_ALLOW__MMAP=false
```

Prüfen, der Start dauert etwa eine Minute. **Erst weitermachen, wenn beides stimmt:**

```bash
curl -s -o /dev/null -w "%{http_code}\n" "https://$ES_URL"        # 401: ohne Passwort kein Zugriff
curl -s -u "elastic:$ES_PW" "https://$ES_URL/_cluster/health"     # "status":"green" oder "yellow"

# bei Problemen
az containerapp logs show -g "$RESOURCE_GROUP" -n d-ca-blog-elastic --tail 100
```

## 5. Backend aktualisieren

```bash
az containerapp secret set -g "$RESOURCE_GROUP" -n d-ca-blog-backend \
    --secrets elastic-password="$ES_PW"

az containerapp update \
    --name "d-ca-blog-backend" \
    --resource-group "$RESOURCE_GROUP" \
    --image "$IMAGE/blog-backend:0.1" \
    --set-env-vars \
        QUARKUS_HIBERNATE_SEARCH_ORM_ELASTICSEARCH_HOSTS="$ES_URL:443" \
        QUARKUS_HIBERNATE_SEARCH_ORM_ELASTICSEARCH_PROTOCOL=https \
        QUARKUS_HIBERNATE_SEARCH_ORM_ELASTICSEARCH_USERNAME=elastic \
        QUARKUS_HIBERNATE_SEARCH_ORM_ELASTICSEARCH_PASSWORD=secretref:elastic-password
```

```bash
curl -s "https://$BACKEND_URL/q/health"                       # alles UP, "indexedBlogs" = Anzahl Blogs
curl -s "https://$BACKEND_URL/blogs?searchString=jedi"        # Treffer mit Highlights

# bei Problemen
az containerapp logs show -g "$RESOURCE_GROUP" -n d-ca-blog-backend --tail 100
```

## 6. Keycloak-Client für die UI anlegen

Keycloak zuerst wecken, es skaliert auf 0:

```bash
curl -s --max-time 180 -o /dev/null -w "%{http_code}\n" "https://$KEYCLOAK_URL/realms/blog"   # 200

KC_TOKEN=$(curl -s "https://$KEYCLOAK_URL/realms/master/protocol/openid-connect/token" \
    -d client_id=admin-cli -d grant_type=password -d username=admin \
    --data-urlencode "password=$KEYCLOAK_ADMIN_PW" | python3 -c "import sys, json; print(json.load(sys.stdin)['access_token'])")

curl -s -w "%{http_code}\n" "https://$KEYCLOAK_URL/admin/realms/blog/clients" \
    -H "Authorization: Bearer $KC_TOKEN" -H "Content-Type: application/json" -d @- <<JSON
{
  "clientId": "blog-ui",
  "secret": "$UI_CLIENT_SECRET",
  "publicClient": false,
  "standardFlowEnabled": true,
  "directAccessGrantsEnabled": false,
  "redirectUris": ["https://$UI_URL/login/oauth2/code/keycloak"],
  "attributes": {
    "post.logout.redirect.uris": "https://$UI_URL/",
    "pkce.code.challenge.method": "S256"
  }
}
JSON
```

`201` heisst angelegt. Bei `409` gibt es den Client schon, dann Secret und Redirect-URI in der Admin Console anpassen.

## 7. Web-UI deployen

`SERVER_FORWARD_HEADERS_STRATEGY` ist nötig, damit die UI hinter dem Ingress `https` in die Redirect-URI schreibt.
Maximal ein Replikat, weil Sessions und Tokens im Speicher liegen.

```bash
az containerapp create \
    --name "d-ca-blog-ui" \
    --resource-group "$RESOURCE_GROUP" \
    --environment "$CONTAINERAPPS_ENV" \
    --image "$IMAGE/blog-ui:0.1" \
    --cpu 0.5 --memory 1.0Gi \
    --min-replicas 0 --max-replicas 1 \
    --ingress external --target-port 8090 \
    --secrets ui-client-secret="$UI_CLIENT_SECRET" \
    --env-vars \
        BLOG_BACKEND_URL="https://$BACKEND_URL" \
        BLOG_KEYCLOAK_ISSUER="https://$KEYCLOAK_URL/realms/blog" \
        BLOG_UI_CLIENT_SECRET=secretref:ui-client-secret \
        SERVER_FORWARD_HEADERS_STRATEGY=framework

echo "https://$UI_URL"
```

Im Browser prüfen: Liste, Suche, Login, Blog erstellen und wiederfinden, Logout.

## 8. Kosten: pausieren und wieder starten

Elasticsearch läuft sonst rund um die Uhr. Der Index liegt nur im Container und geht beim Pausieren verloren, das
Backend baut ihn beim Start neu auf.

```bash
# Pausieren
az containerapp update -g "$RESOURCE_GROUP" -n d-ca-blog-elastic --min-replicas 0
az mysql flexible-server stop -g "$RESOURCE_GROUP" -n "$MYSQL_SERVER_NAME"

# Starten, in dieser Reihenfolge
az mysql flexible-server start -g "$RESOURCE_GROUP" -n "$MYSQL_SERVER_NAME"
az containerapp update -g "$RESOURCE_GROUP" -n d-ca-blog-elastic --min-replicas 1
curl -s -u "elastic:$ES_PW" "https://$ES_URL/_cluster/health"
curl -s "https://$BACKEND_URL/q/health"
```

Zeigt der Health-Check danach einen Fehler beim Suchindex, lief das Backend noch mit dem alten Index. Dann neu starten:

```bash
REVISION=$(az containerapp show -g "$RESOURCE_GROUP" -n d-ca-blog-backend --query properties.latestRevisionName -o tsv)
az containerapp revision restart -g "$RESOURCE_GROUP" -n d-ca-blog-backend --revision "$REVISION"
```


# Nach Vertiefung: Versionen aktualisieren

Keycloak 24.0.5 → 26.8.4, Elasticsearch 9.3.2 → 9.4.10, Backend mit Quarkus 3.40 LTS (Tag `0.2`). MySQL läuft in Azure
schon auf 8.4, `blog-ui` bleibt auf `0.1`. Alles in der **Azure Cloud Shell (Bash)**, nur Schritt 2 lokal.

> Keycloak startet mit **leerer Datenbank** und neu importiertem Realm. In der Admin Console angelegte Benutzer und
> Änderungen gehen verloren, die Blogs bleiben (sie liegen in `blogdb`).

## 1. Variablen setzen und MySQL starten

`ES_PW`, `UI_CLIENT_SECRET` und `OIDC_SECRET` sind die **bisherigen** Werte.

```bash
az account set --subscription "Azure for Students"

RESOURCE_GROUP="d-rg-blog-system"
MYSQL_SERVER_NAME="d-mysql-blog-28576"
DOMAIN="whitestone-31e69687.polandcentral.azurecontainerapps.io"
KEYCLOAK_URL="d-ca-blog-keycloak.$DOMAIN"
BACKEND_URL="d-ca-blog-backend.$DOMAIN"
ES_URL="d-ca-blog-elastic.$DOMAIN"
UI_URL="d-ca-blog-ui.$DOMAIN"
IMAGE="ghcr.io/michael-hftm"

KC_DB_PW='<KC_DB_PW>'
KEYCLOAK_ADMIN_PW='<KEYCLOAK_ADMIN_PW>'
OIDC_SECRET='<OIDC_CLIENT_SECRET>'
ES_PW='<ES_PW>'
UI_CLIENT_SECRET='<UI_CLIENT_SECRET>'

az mysql flexible-server start -g "$RESOURCE_GROUP" -n "$MYSQL_SERVER_NAME"
```

## 2. Backend-Image pushen (lokal)

**Lokal in Git Bash im Projektordner**, auf dem Stand mit den Updates. Docker Desktop muss laufen.

```bash
docker login ghcr.io -u michael-hftm   # Passwort: GitHub-Token mit write:packages
./mvnw clean package -DskipTests -Dquarkus.container-image.tag=0.2
docker push ghcr.io/michael-hftm/blog-backend:0.2
```

## 3. Keycloak aktualisieren

`KC_HOSTNAME_URL` gibt es nicht mehr, neu heisst es `KC_HOSTNAME`. Der Admin-Benutzer war in der alten Datenbank und
wird über `KC_BOOTSTRAP_ADMIN_*` neu angelegt.

```bash
# Datenbank leeren
MYSQL_PWD="$KC_DB_PW" mysql -h "$MYSQL_SERVER_NAME.mysql.database.azure.com" -u kc_user     -e "DROP DATABASE kcdb; CREATE DATABASE kcdb;"

az containerapp secret set -g "$RESOURCE_GROUP" -n d-ca-blog-keycloak     --secrets kc-admin-password="$KEYCLOAK_ADMIN_PW"

az containerapp update     --name "d-ca-blog-keycloak"     --resource-group "$RESOURCE_GROUP"     --image quay.io/keycloak/keycloak:26.8.4     --min-replicas 1     --remove-env-vars KC_HOSTNAME_URL     --set-env-vars         KC_HOSTNAME="https://$KEYCLOAK_URL"         KC_BOOTSTRAP_ADMIN_USERNAME=admin         KC_BOOTSTRAP_ADMIN_PASSWORD=secretref:kc-admin-password
```

Der erste Start legt alle Tabellen an und dauert einige Minuten. **Erst weitermachen, wenn im Log
`Keycloak 26.8.4 ... started` steht:**

```bash
az containerapp logs show -g "$RESOURCE_GROUP" -n d-ca-blog-keycloak --tail 50
```

## 4. Realm importieren

```bash
curl -sf -o blog-realm.json https://raw.githubusercontent.com/Michael-HFTM/ds1-Blog-Project/main/src/blog-realm.json

# lokale Secrets und URLs durch die von Azure ersetzen
OIDC_SECRET="$OIDC_SECRET" UI_CLIENT_SECRET="$UI_CLIENT_SECRET" UI_URL="$UI_URL" python3 - <<'PY'
import json, os
realm = json.load(open("blog-realm.json", encoding="utf-8"))
clients = {client["clientId"]: client for client in realm["clients"]}
clients["backend-service"]["secret"] = os.environ["OIDC_SECRET"]
ui, url = clients["blog-ui"], "https://" + os.environ["UI_URL"]
ui["secret"] = os.environ["UI_CLIENT_SECRET"]
ui["rootUrl"] = url
ui["redirectUris"] = [url + "/login/oauth2/code/keycloak"]
ui["attributes"]["post.logout.redirect.uris"] = url + "/"
json.dump(realm, open("blog-realm-azure.json", "w", encoding="utf-8"))
PY

KC_TOKEN=$(curl -s "https://$KEYCLOAK_URL/realms/master/protocol/openid-connect/token" \
    -d client_id=admin-cli -d grant_type=password -d username=admin \
    --data-urlencode "password=$KEYCLOAK_ADMIN_PW" | python3 -c "import sys, json; print(json.load(sys.stdin)['access_token'])")

curl -s -w "%{http_code}\n" "https://$KEYCLOAK_URL/admin/realms" \
    -H "Authorization: Bearer $KC_TOKEN" -H "Content-Type: application/json" -d @blog-realm-azure.json

rm blog-realm.json blog-realm-azure.json
```

`201` heisst importiert. Kontrolle mit einem Token, die Antwort muss ein `access_token` enthalten:

```bash
curl -s "https://$KEYCLOAK_URL/realms/blog/protocol/openid-connect/token"     -d client_id=backend-service --data-urlencode "client_secret=$OIDC_SECRET"     -d grant_type=password -d username=alice -d password=alice

# Keycloak darf wieder auf 0 skalieren
az containerapp update -g "$RESOURCE_GROUP" -n d-ca-blog-keycloak --min-replicas 0
```

## 5. Elasticsearch und Backend aktualisieren

Zuerst Elasticsearch: der Index ist danach leer, das neue Backend baut ihn beim Start wieder auf.

```bash
az containerapp update -g "$RESOURCE_GROUP" -n d-ca-blog-elastic     --image docker.io/elastic/elasticsearch:9.4.10 --min-replicas 1

# erst weiter, wenn hier "number" : "9.4.10" steht
curl -s -u "elastic:$ES_PW" "https://$ES_URL"

az containerapp update -g "$RESOURCE_GROUP" -n d-ca-blog-backend --image "$IMAGE/blog-backend:0.2"
```

```bash
curl -s --max-time 180 "https://$BACKEND_URL/q/health"        # alles UP, "indexedBlogs" = Anzahl Blogs
curl -s "https://$BACKEND_URL/blogs?searchString=jedi"        # Treffer mit Highlights
```

Im Browser prüfen: Login, Suche, Blog erstellen, Logout. Danach pausieren wie im vorherigen Kapitel, Schritt 8.
