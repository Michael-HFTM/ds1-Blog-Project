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