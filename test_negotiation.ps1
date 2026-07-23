$baseUrl = "http://localhost:8080"
$headersOwner = @{ "Content-Type" = "application/json" }
$headersStartup = @{ "Content-Type" = "application/json" }

Write-Host "1. Owner Logs In"
$ownerLoginBody = @{
    email = "alice@spacentra.com"
    password = "password123"
} | ConvertTo-Json
$ownerLoginRes = Invoke-RestMethod -Uri "$baseUrl/auth/login" -Method Post -Body $ownerLoginBody -Headers @{"Content-Type"="application/json"}
$ownerToken = $ownerLoginRes.token
$headersOwner["Authorization"] = "Bearer $ownerToken"
Write-Host "Owner Token: $ownerToken"

Write-Host "2. Startup Logs In"
$startupLoginBody = @{
    email = "bob@startup1.com"
    password = "password123"
} | ConvertTo-Json
$startupLoginRes = Invoke-RestMethod -Uri "$baseUrl/auth/login" -Method Post -Body $startupLoginBody -Headers @{"Content-Type"="application/json"}
$startupToken = $startupLoginRes.token
$headersStartup["Authorization"] = "Bearer $startupToken"
Write-Host "Startup Token: $startupToken"

Write-Host "3. Owner Creates a Space with Minimum Price"
$spaceBody = @{
    name = "AI Space " + (Get-Date -Format "HHmmss")
    address = "123 Tech Park"
    location = @{
        lat = 12.9716
        lng = 77.5946
        type = "Point"
    }
    totalCapacity = 100
    occupiedCapacity = 0
    facilities = @("WiFi", "Coffee")
    ratePerDay = 50.0
    ratePerMonth = 1000.0
    minimumAcceptedPrice = 800.0
} | ConvertTo-Json
$spaceRes = Invoke-RestMethod -Uri "$baseUrl/api/spaces" -Method Post -Body $spaceBody -Headers $headersOwner
$spaceId = $spaceRes.id
Write-Host "Created Space ID: $spaceId"

Write-Host "4. Startup Starts AI Negotiation"
$inquiryBody = @{
    spaceId = $spaceId
    proposedRent = 700.0
    durationType = "MONTHLY"
    teamSize = 10
} | ConvertTo-Json
$inquiryRes = Invoke-RestMethod -Uri "$baseUrl/api/inquiries" -Method Post -Body $inquiryBody -Headers $headersStartup
$inquiryId = $inquiryRes.id
Write-Host "Inquiry Created (AI_NEGOTIATING): $inquiryId"

Write-Host "5. Startup Chats with AI (Lowball offer - expect rejection/counter)"
$chat1Body = @{
    message = "I want to rent this space for $600."
    proposedPrice = 600.0
} | ConvertTo-Json
$chat1Res = Invoke-RestMethod -Uri "$baseUrl/api/inquiries/$inquiryId/chat" -Method Post -Body $chat1Body -Headers $headersStartup
Write-Host "AI Response: $chat1Res"

Write-Host "6. Startup Chats with AI (Meets minimum - expect accept)"
$chat2Body = @{
    message = "Okay, how about $850?"
    proposedPrice = 850.0
} | ConvertTo-Json
$chat2Res = Invoke-RestMethod -Uri "$baseUrl/api/inquiries/$inquiryId/chat" -Method Post -Body $chat2Body -Headers $headersStartup
Write-Host "AI Response: $chat2Res"

Write-Host "7. Get Transcription"
$transcriptionRes = Invoke-RestMethod -Uri "$baseUrl/api/inquiries/$inquiryId/transcription" -Method Get -Headers $headersStartup
Write-Host "Transcription (Startup view):"
$transcriptionRes | ConvertTo-Json -Depth 5 | Write-Host

Write-Host "8. Check Inquiry Status (Should be AI_ACCEPTED)"
$allInquiries = Invoke-RestMethod -Uri "$baseUrl/api/inquiries" -Method Get -Headers $headersStartup
$myInquiry = $allInquiries | Where-Object { $_.id -eq $inquiryId }
Write-Host "Status: $($myInquiry.status)"

Write-Host "Test Completed."
