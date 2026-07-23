$BASE = "http://localhost:8080"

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

Write-Host "`n--- CREATE SPACES & COMPLAINTS ---"
$space1 = @{ "name" = "Space 1"; "address" = "A"; "location" = @{ "lat" = 1.0; "lng" = 1.0 }; "totalCapacity" = 10; "ratePerDay" = 10.0; "ratePerMonth" = 100.0; "facilities" = @() } | ConvertTo-Json
$s1Id = (Test-Endpoint -Name "Create Space 1" -Method "POST" -Url "/api/spaces" -Token $ownerToken -ExpectedStatus 200 -Body $space1 | ConvertFrom-Json).id

$space2 = @{ "name" = "Space 2"; "address" = "B"; "location" = @{ "lat" = 2.0; "lng" = 2.0 }; "totalCapacity" = 10; "ratePerDay" = 10.0; "ratePerMonth" = 100.0; "facilities" = @() } | ConvertTo-Json
$s2Id = (Test-Endpoint -Name "Create Space 2" -Method "POST" -Url "/api/spaces" -Token $ownerToken -ExpectedStatus 200 -Body $space2 | ConvertFrom-Json).id

$today = (Get-Date)
$b1Id = (Test-Endpoint -Name "Booking S1" -Method "POST" -Url "/api/bookings/direct" -Token $startupToken -ExpectedStatus 200 -Body (@{ "spaceId" = $s1Id; "seatsBooked" = 1; "startDate" = $today.ToString("yyyy-MM-dd"); "endDate" = $today.AddMonths(1).ToString("yyyy-MM-dd") } | ConvertTo-Json) | ConvertFrom-Json).id
$b2Id = (Test-Endpoint -Name "Booking S2" -Method "POST" -Url "/api/bookings/direct" -Token $startupToken -ExpectedStatus 200 -Body (@{ "spaceId" = $s2Id; "seatsBooked" = 1; "startDate" = $today.ToString("yyyy-MM-dd"); "endDate" = $today.AddMonths(1).ToString("yyyy-MM-dd") } | ConvertTo-Json) | ConvertFrom-Json).id

$c1 = (Test-Endpoint -Name "Complaint S1" -Method "POST" -Url "/api/complaints" -Token $startupToken -ExpectedStatus 200 -Body (@{ "spaceId" = $s1Id; "bookingId" = $b1Id; "category" = "WIFI"; "description" = "S1 Wifi" } | ConvertTo-Json) | ConvertFrom-Json).id
$c2 = (Test-Endpoint -Name "Complaint S2" -Method "POST" -Url "/api/complaints" -Token $startupToken -ExpectedStatus 200 -Body (@{ "spaceId" = $s2Id; "bookingId" = $b2Id; "category" = "WIFI"; "description" = "S2 Wifi" } | ConvertTo-Json) | ConvertFrom-Json).id

Write-Host "`n--- CREATE FLOOR MANAGER ---"
$randomNum = Get-Random -Maximum 10000
$fmEmail = "fm_new_m8_$randomNum@fm.com"
$fmBody = @{ "name" = "M8 FM"; "email" = $fmEmail; "password" = "password123"; "spaceId" = $s1Id } | ConvertTo-Json
Test-Endpoint -Name "Create FM for S1" -Method "POST" -Url "/api/floor-managers" -Token $ownerToken -ExpectedStatus 200 -Body $fmBody | Out-Null

$fmToken = (Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body (@{ "email" = $fmEmail; "password" = "password123" } | ConvertTo-Json)).Content | ConvertFrom-Json | Select-Object -ExpandProperty token

Write-Host "`n--- VERIFY COMPLAINTS ACCESSIBILITY ---"
$fmComplaints = @(Test-Endpoint -Name "Get Complaints as FM" -Method "GET" -Url "/api/complaints" -Token $fmToken -ExpectedStatus 200 | ConvertFrom-Json)

if ($fmComplaints.Length -eq 1 -and $fmComplaints[0].spaceId -eq $s1Id) {
    Write-Host "[PASS] Floor Manager sees exactly 1 complaint for their assigned space." -ForegroundColor Green
} else {
    Write-Host "[FAIL] Floor Manager should see 1 complaint, but got $($fmComplaints.Length)." -ForegroundColor Red
}
