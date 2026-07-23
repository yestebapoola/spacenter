$BASE = "http://localhost:8080"

function Test-Endpoint {
    param([string]$Name, [string]$Method, [string]$Url, [string]$Token, [int]$ExpectedStatus, [string]$Body)
    $headers = @{ "Content-Type" = "application/json" }
    if ($Token) { $headers["Authorization"] = "Bearer $Token" }
    try {
        if ($Body) { $resp = Invoke-WebRequest -Uri "$BASE$Url" -Method $Method -Headers $headers -Body $Body -ErrorAction Stop }
        else { $resp = Invoke-WebRequest -Uri "$BASE$Url" -Method $Method -Headers $headers -ErrorAction Stop }
        $code = $resp.StatusCode
        $content = $resp.Content
    } catch {
        $code = $_.Exception.Response.StatusCode.value__
        $content = $_.Exception.Response.GetResponseStream() | %{ (New-Object IO.StreamReader($_)).ReadToEnd() }
    }
    if ($code -eq $ExpectedStatus) {
        Write-Host "[PASS] [got:$code exp:$ExpectedStatus] $Name" -ForegroundColor Green
        return $content
    } else {
        Write-Host "[FAIL] [got:$code exp:$ExpectedStatus] $Name" -ForegroundColor Red
        Write-Host "   Response: $content" -ForegroundColor DarkGray
        return $null
    }
}

Write-Host "`n--- GETTING TOKENS ---"
$ownerToken = (Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body (@{ "email" = "alice@spacentra.com"; "password" = "password123" } | ConvertTo-Json)).Content | ConvertFrom-Json | Select-Object -ExpandProperty token
$startupToken = (Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body (@{ "email" = "bob@startup1.com"; "password" = "password123" } | ConvertTo-Json)).Content | ConvertFrom-Json | Select-Object -ExpandProperty token

Write-Host "`n--- SCENARIO 1: BOOKING & COMPLAINT ---"
$spaceBody = @{ "name" = "Notif Space"; "address" = "A"; "location" = @{ "lat" = 1.0; "lng" = 1.0 }; "totalCapacity" = 10; "ratePerDay" = 10.0; "ratePerMonth" = 100.0; "facilities" = @() } | ConvertTo-Json
$s1Id = (Test-Endpoint -Name "Create Space" -Method "POST" -Url "/api/spaces" -Token $ownerToken -ExpectedStatus 200 -Body $spaceBody | ConvertFrom-Json).id

$today = (Get-Date)
$b1Id = (Test-Endpoint -Name "Create Booking" -Method "POST" -Url "/api/bookings/direct" -Token $startupToken -ExpectedStatus 200 -Body (@{ "spaceId" = $s1Id; "seatsBooked" = 1; "startDate" = $today.ToString("yyyy-MM-dd"); "endDate" = $today.AddMonths(1).ToString("yyyy-MM-dd") } | ConvertTo-Json) | ConvertFrom-Json).id

$c1Id = (Test-Endpoint -Name "Raise Complaint" -Method "POST" -Url "/api/complaints" -Token $startupToken -ExpectedStatus 200 -Body (@{ "spaceId" = $s1Id; "bookingId" = $b1Id; "category" = "WIFI"; "description" = "Wifi is down" } | ConvertTo-Json) | ConvertFrom-Json).id
Test-Endpoint -Name "Update Complaint (ACK)" -Method "PUT" -Url "/api/complaints/$c1Id" -Token $ownerToken -ExpectedStatus 200 -Body (@{ "status" = "ACKNOWLEDGED"; "note" = "Looking into it" } | ConvertTo-Json) | Out-Null

Write-Host "`n--- SCENARIO 2: INQUIRY ---"
$inqId = (Test-Endpoint -Name "Submit Inquiry" -Method "POST" -Url "/api/inquiries" -Token $startupToken -ExpectedStatus 200 -Body (@{ "spaceId" = $s1Id; "message" = "Can I get a discount?" } | ConvertTo-Json) | ConvertFrom-Json).id
Test-Endpoint -Name "Counter Inquiry" -Method "PUT" -Url "/api/inquiries/$inqId" -Token $ownerToken -ExpectedStatus 200 -Body (@{ "status" = "COUNTERED"; "message" = "How about 10%?" } | ConvertTo-Json) | Out-Null
Test-Endpoint -Name "Accept Inquiry" -Method "PUT" -Url "/api/inquiries/$inqId" -Token $startupToken -ExpectedStatus 200 -Body (@{ "status" = "ACCEPTED" } | ConvertTo-Json) | Out-Null

Write-Host "`n--- CHECKING NOTIFICATIONS ---"
$ownerNotifs = @(Test-Endpoint -Name "Get Owner Notifications" -Method "GET" -Url "/api/notifications" -Token $ownerToken -ExpectedStatus 200 | ConvertFrom-Json)
$startupNotifs = @(Test-Endpoint -Name "Get Startup Notifications" -Method "GET" -Url "/api/notifications" -Token $startupToken -ExpectedStatus 200 | ConvertFrom-Json)

$ownerTypes = $ownerNotifs | Select-Object -ExpandProperty type
$startupTypes = $startupNotifs | Select-Object -ExpandProperty type

if ("BOOKING_CREATED" -in $ownerTypes -and "INQUIRY_RECEIVED" -in $ownerTypes -and "INQUIRY_ACCEPTED" -in $ownerTypes) {
    Write-Host "[PASS] Owner has all expected notifications." -ForegroundColor Green
} else {
    Write-Host "[FAIL] Owner is missing notifications! Found: $ownerTypes" -ForegroundColor Red
}

if ("COMPLAINT_STATUS_CHANGED" -in $startupTypes -and "INQUIRY_COUNTERED" -in $startupTypes) {
    Write-Host "[PASS] Startup has all expected notifications." -ForegroundColor Green
} else {
    Write-Host "[FAIL] Startup is missing notifications! Found: $startupTypes" -ForegroundColor Red
}
