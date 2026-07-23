# ============================================================
# Spacentra Backend — Scheduled Jobs Test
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
$loginOwner = @{ "email" = "alice@spacentra.com"; "password" = "password123" } | ConvertTo-Json
$ownerToken = (Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body $loginOwner).Content | ConvertFrom-Json | Select-Object -ExpandProperty token

$loginStartup = @{ "email" = "bob@startup1.com"; "password" = "password123" } | ConvertTo-Json
$startupToken = (Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body $loginStartup).Content | ConvertFrom-Json | Select-Object -ExpandProperty token

Write-Host "`n--- CLEARING OLD SPACES ---"
$mySpaces = Invoke-WebRequest -Uri "$BASE/api/spaces/my-spaces" -Method GET -Headers @{"Authorization"="Bearer $ownerToken"}
$mySpacesList = $mySpaces.Content | ConvertFrom-Json
foreach ($s in $mySpacesList) {
    Invoke-WebRequest -Uri "$BASE/api/spaces/$($s.id)" -Method DELETE -Headers @{"Authorization"="Bearer $ownerToken"}
}

Write-Host "`n--- CREATING SPACE ---"
$spaceBody = @{
    "name" = "Job Test Space"; "address" = "Scheduled Ave";
    "location" = @{ "lat" = 10.0; "lng" = 10.0 };
    "totalCapacity" = 10; "occupiedCapacity" = 0;
    "facilities" = @("WiFi");
    "ratePerDay" = 10.0; "ratePerMonth" = 200.0; "floorManagerIds" = @()
} | ConvertTo-Json
$spaceId = (Test-Endpoint -Name "Create Space" -Method "POST" -Url "/api/spaces" -Token $ownerToken -ExpectedStatus 200 -Body $spaceBody | ConvertFrom-Json).id

Write-Host "`n--- CREATING BOOKINGS ---"
$today = (Get-Date)
$startDate = $today.ToString("yyyy-MM-dd")
$futureDate = $today.AddMonths(1).ToString("yyyy-MM-dd")

$bookingBody = @{
    "spaceId" = $spaceId; "seatsBooked" = 1;
    "startDate" = $startDate; "endDate" = $futureDate
} | ConvertTo-Json

$b1 = (Test-Endpoint -Name "Create Booking 1" -Method "POST" -Url "/api/bookings/direct" -Token $startupToken -ExpectedStatus 200 -Body $bookingBody | ConvertFrom-Json).id
$b2 = (Test-Endpoint -Name "Create Booking 2" -Method "POST" -Url "/api/bookings/direct" -Token $startupToken -ExpectedStatus 200 -Body $bookingBody | ConvertFrom-Json).id
$b3 = (Test-Endpoint -Name "Create Booking 3" -Method "POST" -Url "/api/bookings/direct" -Token $startupToken -ExpectedStatus 200 -Body $bookingBody | ConvertFrom-Json).id

Write-Host "`n--- MANIPULATING DATES FOR JOBS ---"
$plus15 = $today.AddDays(15).ToString("yyyy-MM-dd")
$minus1 = $today.AddDays(-1).ToString("yyyy-MM-dd")

Test-Endpoint -Name "Backdate Booking 1 (AutoRenew=true, +15 days)" -Method "PUT" -Url "/api/test-utils/bookings/$b1/dates?endDate=$plus15&autoRenew=true" -Token $ownerToken -ExpectedStatus 200 -Body "" | Out-Null
Test-Endpoint -Name "Backdate Booking 2 (AutoRenew=false, +15 days)" -Method "PUT" -Url "/api/test-utils/bookings/$b2/dates?endDate=$plus15&autoRenew=false" -Token $ownerToken -ExpectedStatus 200 -Body "" | Out-Null
Test-Endpoint -Name "Backdate Booking 3 (AutoRenew=false, -1 days)" -Method "PUT" -Url "/api/test-utils/bookings/$b3/dates?endDate=$minus1&autoRenew=false" -Token $ownerToken -ExpectedStatus 200 -Body "" | Out-Null


Write-Host "`n--- RUNNING SCHEDULED JOBS MANUALLY ---"
Test-Endpoint -Name "Trigger Jobs" -Method "POST" -Url "/api/jobs/trigger-booking-job" -Token $ownerToken -ExpectedStatus 200 -Body "" | Out-Null

Write-Host "`n--- VERIFYING RESULTS ---"

$resB1 = (Invoke-WebRequest -Uri "$BASE/api/bookings/$b1" -Method GET -Headers @{"Authorization"="Bearer $ownerToken"}).Content | ConvertFrom-Json
$resB2 = (Invoke-WebRequest -Uri "$BASE/api/bookings/$b2" -Method GET -Headers @{"Authorization"="Bearer $ownerToken"}).Content | ConvertFrom-Json
$resB3 = (Invoke-WebRequest -Uri "$BASE/api/bookings/$b3" -Method GET -Headers @{"Authorization"="Bearer $ownerToken"}).Content | ConvertFrom-Json
$resSpace = (Invoke-WebRequest -Uri "$BASE/api/spaces/$spaceId" -Method GET).Content | ConvertFrom-Json

# B1 (Auto-Renew): Should still be ACTIVE, and endDate extended by 6 months
$expectedB1Date = [datetime]::Parse($plus15).AddMonths(6).ToString("yyyy-MM-dd")
if ($resB1.status -eq "ACTIVE" -and $resB1.endDate -eq $expectedB1Date) {
    Write-Host "[PASS] Booking 1 Auto-Renewed correctly (+6 months). Date: $($resB1.endDate)" -ForegroundColor Green
    $pass++
} else {
    Write-Host "[FAIL] Booking 1 failed Auto-Renew. Status: $($resB1.status), Date: $($resB1.endDate)" -ForegroundColor Red
    $fail++
}

# B2 (Notice Period): Should be NOTICE_PERIOD
if ($resB2.status -eq "NOTICE_PERIOD" -and $resB2.noticeGivenDate) {
    Write-Host "[PASS] Booking 2 moved to NOTICE_PERIOD. Notice Date: $($resB2.noticeGivenDate)" -ForegroundColor Green
    $pass++
} else {
    Write-Host "[FAIL] Booking 2 failed Notice Period. Status: $($resB2.status)" -ForegroundColor Red
    $fail++
}

# B3 (Ended): Should be ENDED and Space Capacity restored
if ($resB3.status -eq "ENDED" -and $resSpace.occupiedCapacity -eq 2 -and $resSpace.availableSeatsNow -eq 8) {
    Write-Host "[PASS] Booking 3 ENDED and Seats (1) successfully released to Space!" -ForegroundColor Green
    $pass++
} else {
    Write-Host "[FAIL] Booking 3 failed to END or Space capacity is wrong. BookingStatus: $($resB3.status), SpaceOccupied: $($resSpace.occupiedCapacity)" -ForegroundColor Red
    $fail++
}

Write-Host "`n================================================"
Write-Host "  RESULTS: PASSED=$pass  FAILED=$fail"
Write-Host "================================================"
