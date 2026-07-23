# ============================================================
# Spacentra Backend — Space Search & Filter API Test Suite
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
$res = Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body $loginOwner
$ownerToken = ($res.Content | ConvertFrom-Json).token
Write-Host "Owner Token: $ownerToken"

Write-Host "`n--- CLEARING OLD SPACES ---"
$mySpaces = Invoke-WebRequest -Uri "$BASE/api/spaces/my-spaces" -Method GET -Headers @{"Authorization"="Bearer $ownerToken"}
$mySpacesList = $mySpaces.Content | ConvertFrom-Json
foreach ($s in $mySpacesList) {
    Invoke-WebRequest -Uri "$BASE/api/spaces/$($s.id)" -Method DELETE -Headers @{"Authorization"="Bearer $ownerToken"}
}
Write-Host "Cleared old spaces."

Write-Host "`n--- POST /api/spaces (Creating Test Data) ---"
$space1 = @{
    "name" = "Budget Co-Working"; "address" = "Downtown";
    "location" = @{ "lat" = 37.7749; "lng" = -122.4194 };
    "totalCapacity" = 10; "occupiedCapacity" = 5; # available = 5
    "facilities" = @("WiFi");
    "ratePerDay" = 10.0; "ratePerMonth" = 200.0; "floorManagerIds" = @()
} | ConvertTo-Json
$res1 = Test-Endpoint -Name "Create Space 1 (Budget)" -Method "POST" -Url "/api/spaces" -Token $ownerToken -ExpectedStatus 200 -Body $space1

$space2 = @{
    "name" = "Premium Exec Suite"; "address" = "Uptown";
    "location" = @{ "lat" = 37.7750; "lng" = -122.4190 }; # very close to space 1
    "totalCapacity" = 50; "occupiedCapacity" = 10; # available = 40
    "facilities" = @("WiFi", "AC", "Coffee", "Gym");
    "ratePerDay" = 50.0; "ratePerMonth" = 1000.0; "floorManagerIds" = @()
} | ConvertTo-Json
$res2 = Test-Endpoint -Name "Create Space 2 (Premium)" -Method "POST" -Url "/api/spaces" -Token $ownerToken -ExpectedStatus 200 -Body $space2

$space3 = @{
    "name" = "Remote Cabin"; "address" = "Far Away";
    "location" = @{ "lat" = 40.7128; "lng" = -74.0060 }; # NY
    "totalCapacity" = 2; "occupiedCapacity" = 0; # available = 2
    "facilities" = @("WiFi", "Coffee");
    "ratePerDay" = 20.0; "ratePerMonth" = 500.0; "floorManagerIds" = @()
} | ConvertTo-Json
$res3 = Test-Endpoint -Name "Create Space 3 (Remote)" -Method "POST" -Url "/api/spaces" -Token $ownerToken -ExpectedStatus 200 -Body $space3

Write-Host "`n--- GET /api/spaces/search ---"
$res = Test-Endpoint -Name "Search by maxBudget (300)" -Method "GET" -Url "/api/spaces/search?maxBudget=300" -Token "" -ExpectedStatus 200 -Body ""
$data = $res | ConvertFrom-Json
if ($data.content.length -eq 1) { Write-Host "  -> Correctly found 1 space (Budget Co-Working)" -ForegroundColor Green } else { Write-Host "  -> Expected 1, found $($data.content.length)" -ForegroundColor Red; $fail++ }

$res = Test-Endpoint -Name "Search by teamSize (10)" -Method "GET" -Url "/api/spaces/search?teamSize=10" -Token "" -ExpectedStatus 200 -Body ""
$data = $res | ConvertFrom-Json
if ($data.content.length -eq 1 -and $data.content[0].name -eq "Premium Exec Suite") { Write-Host "  -> Correctly found Premium space" -ForegroundColor Green } else { Write-Host "  -> Expected 1 Premium space" -ForegroundColor Red; $fail++ }

$res = Test-Endpoint -Name "Search by facilities (Gym, AC)" -Method "GET" -Url "/api/spaces/search?facilities=Gym,AC" -Token "" -ExpectedStatus 200 -Body ""
$data = $res | ConvertFrom-Json
if ($data.content.length -eq 1) { Write-Host "  -> Correctly found 1 space" -ForegroundColor Green } else { Write-Host "  -> Failed facilities match" -ForegroundColor Red; $fail++ }

$res = Test-Endpoint -Name "Search by location (radius 5km from SF)" -Method "GET" -Url "/api/spaces/search?lat=37.7749&lng=-122.4194&radiusKm=5" -Token "" -ExpectedStatus 200 -Body ""
$data = $res | ConvertFrom-Json
if ($data.content.length -eq 2) { Write-Host "  -> Correctly found 2 spaces in SF" -ForegroundColor Green } else { Write-Host "  -> Expected 2, found $($data.content.length)" -ForegroundColor Red; $fail++ }

$res = Test-Endpoint -Name "Search by location (radius 5km from NY)" -Method "GET" -Url "/api/spaces/search?lat=40.7128&lng=-74.0060&radiusKm=5" -Token "" -ExpectedStatus 200 -Body ""
$data = $res | ConvertFrom-Json
if ($data.content.length -eq 1) { Write-Host "  -> Correctly found 1 space in NY" -ForegroundColor Green } else { Write-Host "  -> Expected 1, found $($data.content.length)" -ForegroundColor Red; $fail++ }

Write-Host "`n================================================"
Write-Host "  RESULTS: PASSED=$pass  FAILED=$fail"
Write-Host "================================================"
