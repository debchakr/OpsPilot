# One-time setup (Windows PowerShell): tells Splunk to monitor the apps' log folder.
# Run from the docker folder AFTER Splunk shows as "healthy" in `docker ps` (2-3 minutes after start).
$pw = if ($env:SPLUNK_PASSWORD) { $env:SPLUNK_PASSWORD } else { "ChangeMe123!" }
docker compose exec splunk sudo -u splunk /opt/splunk/bin/splunk add monitor /opt/app-logs `
    -index main -sourcetype spring_boot_log -auth "admin:$pw"
