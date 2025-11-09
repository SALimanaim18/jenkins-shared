// vars/notifySpringBoot.groovy
def call() {
    // Configuration — adapte l'URL si nécessaire (localhost ou host.docker.internal)
    def webhookHost = 'localhost' // ou 'host.docker.internal' si Jenkins dans container Docker
    def webhookPort = '8081'
    def webhookUrl = "http://${webhookHost}:${webhookPort}/api/jenkins-logs/webhook"
    def token = 'test' // doit correspondre à webhook.secret-token dans application.properties

    def jobName = env.JOB_NAME ?: 'unknown'
    def buildNumber = env.BUILD_NUMBER ?: '0'
    def buildStatus = currentBuild?.currentResult ?: 'UNKNOWN'

    echo "========================================================"
    echo "Sending webhook to Log Collector"
    echo "Job: ${jobName} | Build: ${buildNumber} | Status: ${buildStatus}"
    echo "========================================================"

    def fullUrl = "${webhookUrl}?jobName=${jobName}&buildNumber=${buildNumber}&buildStatus=${buildStatus}&token=${token}"
    echo "Webhook URL: ${fullUrl}"

    try {
        def isWindows = System.getProperty('os.name').toLowerCase().contains('win')
        def response = ''
        if (isWindows) {
            echo "Detected Windows OS - using bat() with curl.exe"
            // Utilise curl.exe (installé sur Windows 10+). Si absent, installe curl ou adapte avec PowerShell Invoke-RestMethod.
            response = bat(script: """@echo off
curl.exe -s -S -X POST "${fullUrl}" -w "\\n%%{http_code}" """, returnStdout: true).trim()
        } else {
            echo "Detected Unix/Linux OS - using sh() with curl"
            response = sh(script: """curl -s -S -X POST "${fullUrl}" -w "\\n%{http_code}" """, returnStdout: true).trim()
        }

        def lines = response.split('\\n')
        def httpCode = lines[-1].trim()
        def body = lines.size() > 1 ? lines[0..-2].join('\\n') : ''

        echo "HTTP Response Code: ${httpCode}"
        if (body) { echo "Response Body: ${body}" }

        if (httpCode == '200' || httpCode == '201' || httpCode.toInteger() == 200 || httpCode.toInteger() == 201) {
            echo "✅ SUCCESS - Webhook sent successfully!"
            return true
        } else {
            echo "⚠️ WARNING - Webhook returned status code: ${httpCode}"
            return false
        }
    } catch (Exception e) {
        echo "❌ ERROR sending webhook: ${e.message}"
        e.printStackTrace()
        return false
    }
}
