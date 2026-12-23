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