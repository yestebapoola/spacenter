# ============================================================
# Spacentra Backend — Booking Concurrency Test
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
$resOwner = Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body $loginOwner
$ownerToken = ($resOwner.Content | ConvertFrom-Json).token

# Startup 1
$loginStartup1 = @{ "email" = "bob@startup1.com"; "password" = "password123" } | ConvertTo-Json
$resStartup1 = Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body $loginStartup1
$startupToken1 = ($resStartup1.Content | ConvertFrom-Json).token

# Register and Login Startup 2
try {
    $registerStartup2 = @{ "email" = "charlie@startup2.com"; "password" = "password123"; "name" = "Charlie"; "role" = "STARTUP" } | ConvertTo-Json
    Invoke-WebRequest -Uri "$BASE/auth/signup" -Method POST -Headers @{"Content-Type"="application/json"} -Body $registerStartup2 -ErrorAction SilentlyContinue
} catch {}
$loginStartup2 = @{ "email" = "charlie@startup2.com"; "password" = "password123" } | ConvertTo-Json
$resStartup2 = Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body $loginStartup2
$startupToken2 = ($resStartup2.Content | ConvertFrom-Json).token

Write-Host "`n--- CREATING SPACE (1 SEAT AVAILABLE) ---"
$spaceBody = @{
    "name" = "Bangalore Tech Hub"; "address" = "Koramangala, Bangalore";
    "location" = @{ "lat" = 12.9352; "lng" = 77.6245 };
    "totalCapacity" = 1; "occupiedCapacity" = 0;
    "facilities" = @("WiFi");
    "ratePerDay" = 20.0; "ratePerMonth" = 400.0; "floorManagerIds" = @()
} | ConvertTo-Json

$resSpace = Test-Endpoint -Name "Create 1-Seat Space" -Method "POST" -Url "/api/spaces" -Token $ownerToken -ExpectedStatus 200 -Body $spaceBody
$spaceId = ($resSpace | ConvertFrom-Json).id

Write-Host "`n--- CONCURRENT BOOKING TEST ---"
$bookingBody = @{
    "spaceId" = $spaceId;
    "seatsBooked" = 1;
    "startDate" = "2026-08-01";
    "endDate" = "2026-09-01"
} | ConvertTo-Json

$scriptBlock = {
    param($BaseUrl, $Token, $Body, $JobName)
    $headers = @{ "Content-Type" = "application/json"; "Authorization" = "Bearer $Token" }
    try {
        $resp = Invoke-WebRequest -Uri "$BaseUrl/api/bookings/direct" -Method POST -Headers $headers -Body $Body -ErrorAction Stop
        return @{ "JobName" = $JobName; "Code" = $resp.StatusCode; "Content" = $resp.Content }
    } catch {
        $code = $_.Exception.Response.StatusCode.value__
        $content = $_.Exception.Response.GetResponseStream() | %{ (New-Object IO.StreamReader($_)).ReadToEnd() }
        return @{ "JobName" = $JobName; "Code" = $code; "Content" = $content }
    }
}

# Run both requests concurrently
$job1 = Start-Job -ScriptBlock $scriptBlock -ArgumentList $BASE, $startupToken1, $bookingBody, "Startup1"
$job2 = Start-Job -ScriptBlock $scriptBlock -ArgumentList $BASE, $startupToken2, $bookingBody, "Startup2"

Wait-Job -Job $job1, $job2 | Out-Null
$res1 = Receive-Job -Job $job1
$res2 = Receive-Job -Job $job2

$codes = @($res1.Code, $res2.Code)
if ($codes -contains 200 -and $codes -contains 409) {
    Write-Host "[PASS] One booking succeeded (200) and one failed (409)" -ForegroundColor Green
    $pass++
} else {
    Write-Host "[FAIL] Concurrency test failed. Got codes: $($res1.Code), $($res2.Code)" -ForegroundColor Red
    Write-Host "R1: $($res1.Content)"
    Write-Host "R2: $($res2.Content)"
    $fail++
}

Write-Host "`n--- VERIFYING SPACE CAPACITY ---"
$resSpaceAfter = Invoke-WebRequest -Uri "$BASE/api/spaces/$spaceId" -Method GET
$spaceAfter = $resSpaceAfter.Content | ConvertFrom-Json
if ($spaceAfter.availableSeatsNow -eq 0 -and $spaceAfter.occupiedCapacity -eq 1) {
    Write-Host "[PASS] Space capacity accurately updated to 0" -ForegroundColor Green
    $pass++
} else {
    Write-Host "[FAIL] Space capacity is wrong. Available: $($spaceAfter.availableSeatsNow)" -ForegroundColor Red
    $fail++
}

Write-Host "`n================================================"
Write-Host "  RESULTS: PASSED=$pass  FAILED=$fail"
Write-Host "================================================"
