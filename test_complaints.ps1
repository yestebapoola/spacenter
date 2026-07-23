# ============================================================
# Spacentra Backend — Complaint Management Test
# ============================================================
$BASE = "http://localhost:8080"
$pass = 0
$fail = 0

function Test-Endpoint {
    param(
        [string]$Name,
        [string]$Method,
        [string]$Url,
        [string]$Token,
        [int]$ExpectedStatus,
        [string]$Body
    )
    
    $headers = @{ "Content-Type" = "application/json" }
    if ($Token) { $headers["Authorization"] = "Bearer $Token" }
    
    try {
        if ($Body) {
            $resp = Invoke-WebRequest -Uri "$BASE$Url" -Method $Method -Headers $headers -Body $Body -ErrorAction Stop
        } else {
            $resp = Invoke-WebRequest -Uri "$BASE$Url" -Method $Method -Headers $headers -ErrorAction Stop
        }
        $code = $resp.StatusCode
        $content = $resp.Content
    } catch {
        $code = $_.Exception.Response.StatusCode.value__
        $content = $_.Exception.Response.GetResponseStream() | %{ (New-Object IO.StreamReader($_)).ReadToEnd() }
    }
    
    if ($code -eq $ExpectedStatus) {
        Write-Host "[PASS] [got:$code exp:$ExpectedStatus] $Name" -ForegroundColor Green
        $script:pass++
        return $content
    } else {
        Write-Host "[FAIL] [got:$code exp:$ExpectedStatus] $Name" -ForegroundColor Red
        Write-Host "   Response: $content" -ForegroundColor DarkGray
        $script:fail++
        return $null
    }
}

Write-Host "`n--- GETTING TOKENS ---"

$ownerToken = (Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body (@{ "email" = "alice@spacentra.com"; "password" = "password123" } | ConvertTo-Json)).Content | ConvertFrom-Json | Select-Object -ExpandProperty token
$startupToken = (Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body (@{ "email" = "bob@startup1.com"; "password" = "password123" } | ConvertTo-Json)).Content | ConvertFrom-Json | Select-Object -ExpandProperty token

# Register Floor Manager using Owner Token
try {
    $registerFM = @{ "email" = "david@fm.com"; "password" = "password123"; "name" = "David" } | ConvertTo-Json
    Invoke-WebRequest -Uri "$BASE/auth/create-floor-manager" -Method POST -Headers @{"Content-Type"="application/json"; "Authorization"="Bearer $ownerToken"} -Body $registerFM -ErrorAction SilentlyContinue
} catch {}

$fmToken = (Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body (@{ "email" = "david@fm.com"; "password" = "password123" } | ConvertTo-Json)).Content | ConvertFrom-Json | Select-Object -ExpandProperty token

Write-Host "`n--- PREPARING SPACE & BOOKING ---"
$spaceBody = @{
    "name" = "Complaint Test Space"; "address" = "Defect Ave";
    "location" = @{ "lat" = 12.0; "lng" = 12.0 };
    "totalCapacity" = 5; "occupiedCapacity" = 0;
    "facilities" = @("WiFi");
    "ratePerDay" = 10.0; "ratePerMonth" = 200.0; "floorManagerIds" = @()
} | ConvertTo-Json
$spaceId = (Test-Endpoint -Name "Create Space" -Method "POST" -Url "/api/spaces" -Token $ownerToken -ExpectedStatus 200 -Body $spaceBody | ConvertFrom-Json).id

$today = (Get-Date)
$bookingBody = @{
    "spaceId" = $spaceId; "seatsBooked" = 1;
    "startDate" = $today.ToString("yyyy-MM-dd"); "endDate" = $today.AddMonths(1).ToString("yyyy-MM-dd")
} | ConvertTo-Json
$bookingId = (Test-Endpoint -Name "Create Booking" -Method "POST" -Url "/api/bookings/direct" -Token $startupToken -ExpectedStatus 200 -Body $bookingBody | ConvertFrom-Json).id


Write-Host "`n--- COMPLAINT CRUD & RBAC ---"
$complaintBody = @{
    "spaceId" = $spaceId;
    "bookingId" = $bookingId;
    "category" = "WIFI";
    "description" = "Internet keeps dropping every 5 mins!"
} | ConvertTo-Json

$complaintId = (Test-Endpoint -Name "Startup Raises Complaint" -Method "POST" -Url "/api/complaints" -Token $startupToken -ExpectedStatus 200 -Body $complaintBody | ConvertFrom-Json).id

$updateByStartup = @{ "status" = "RESOLVED" } | ConvertTo-Json
Test-Endpoint -Name "Startup tries to RESOLVE (Should fail 403)" -Method "PUT" -Url "/api/complaints/$complaintId" -Token $startupToken -ExpectedStatus 403 -Body $updateByStartup | Out-Null

$updateByOwner = @{ "status" = "ACKNOWLEDGED"; "note" = "Looking into it" } | ConvertTo-Json
Test-Endpoint -Name "Owner updates to ACKNOWLEDGED" -Method "PUT" -Url "/api/complaints/$complaintId" -Token $ownerToken -ExpectedStatus 200 -Body $updateByOwner | Out-Null

$updateByFm = @{ "status" = "RESOLVED"; "note" = "Rebooted the router. Verified working." } | ConvertTo-Json
Test-Endpoint -Name "Floor Manager updates to RESOLVED" -Method "PUT" -Url "/api/complaints/$complaintId" -Token $fmToken -ExpectedStatus 200 -Body $updateByFm | Out-Null

Write-Host "`n--- VERIFYING ACTIVITY LOG ---"
$finalComplaint = (Invoke-WebRequest -Uri "$BASE/api/complaints/$complaintId" -Method GET -Headers @{"Authorization"="Bearer $ownerToken"}).Content | ConvertFrom-Json

if ($finalComplaint.status -eq "RESOLVED" -and $finalComplaint.activityLog.Count -eq 3) {
    Write-Host "[PASS] Complaint is RESOLVED and contains 3 Activity Log entries." -ForegroundColor Green
    $pass++
} else {
    Write-Host "[FAIL] Complaint Verification Failed. Status: $($finalComplaint.status), Logs: $($finalComplaint.activityLog.Count)" -ForegroundColor Red
    $fail++
}

Write-Host "`n================================================"
Write-Host "  RESULTS: PASSED=$pass  FAILED=$fail"
Write-Host "================================================"
