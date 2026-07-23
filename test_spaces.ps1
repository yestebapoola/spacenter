# ============================================================
# Spacentra Backend — Space Listing API Test Suite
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
# Login Alice (Owner)
$loginOwner = @{ "email" = "alice@spacentra.com"; "password" = "password123" } | ConvertTo-Json
$res = Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body $loginOwner
$ownerToken = ($res.Content | ConvertFrom-Json).token
Write-Host "Owner Token: $ownerToken"

# Login Bob (Startup)
$loginStartup = @{ "email" = "bob@startup1.com"; "password" = "password123" } | ConvertTo-Json
$res2 = Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body $loginStartup
$startupToken = ($res2.Content | ConvertFrom-Json).token
Write-Host "Startup Token: $startupToken"

Write-Host "`n--- POST /api/spaces ---"
$spaceBody = @{
    "name" = "Premium Workspace A";
    "address" = "123 Tech Park";
    "location" = @{ "lat" = 12.9716; "lng" = 77.5946 };
    "totalCapacity" = 100;
    "occupiedCapacity" = 0;
    "facilities" = @("WiFi", "AC", "Coffee");
    "ratePerDay" = 50.0;
    "ratePerMonth" = 1000.0;
    "floorManagerIds" = @()
} | ConvertTo-Json

$resStr = Test-Endpoint -Name "Owner creates Space" -Method "POST" -Url "/api/spaces" -Token $ownerToken -ExpectedStatus 200 -Body $spaceBody
$spaceId = ""
if ($resStr) {
    $spaceId = ($resStr | ConvertFrom-Json).id
    Write-Host "Created Space ID: $spaceId"
}

Test-Endpoint -Name "Startup tries to create Space" -Method "POST" -Url "/api/spaces" -Token $startupToken -ExpectedStatus 403 -Body $spaceBody
Test-Endpoint -Name "No token tries to create Space" -Method "POST" -Url "/api/spaces" -Token "" -ExpectedStatus 401 -Body $spaceBody

Write-Host "`n--- GET /api/spaces ---"
Test-Endpoint -Name "Public can list spaces" -Method "GET" -Url "/api/spaces" -Token "" -ExpectedStatus 200 -Body ""

Write-Host "`n--- GET /api/spaces/{id} ---"
if ($spaceId) {
    Test-Endpoint -Name "Public can get space by ID" -Method "GET" -Url "/api/spaces/$spaceId" -Token "" -ExpectedStatus 200 -Body ""
}

Write-Host "`n--- GET /api/spaces/my-spaces ---"
Test-Endpoint -Name "Owner can list their spaces" -Method "GET" -Url "/api/spaces/my-spaces" -Token $ownerToken -ExpectedStatus 200 -Body ""
Test-Endpoint -Name "Startup tries to list my-spaces" -Method "GET" -Url "/api/spaces/my-spaces" -Token $startupToken -ExpectedStatus 403 -Body ""

Write-Host "`n--- PUT /api/spaces/{id} ---"
if ($spaceId) {
    $updateBody = @{
        "name" = "Updated Workspace A";
        "address" = "123 Tech Park";
        "location" = @{ "lat" = 12.9716; "lng" = 77.5946 };
        "totalCapacity" = 150;
        "occupiedCapacity" = 10;
        "facilities" = @("WiFi", "AC", "Coffee", "Gym");
        "ratePerDay" = 60.0;
        "ratePerMonth" = 1200.0;
        "floorManagerIds" = @()
    } | ConvertTo-Json
    Test-Endpoint -Name "Owner updates Space" -Method "PUT" -Url "/api/spaces/$spaceId" -Token $ownerToken -ExpectedStatus 200 -Body $updateBody
    Test-Endpoint -Name "Startup tries to update Space" -Method "PUT" -Url "/api/spaces/$spaceId" -Token $startupToken -ExpectedStatus 403 -Body $updateBody
}

Write-Host "`n--- DELETE /api/spaces/{id} ---"
if ($spaceId) {
    Test-Endpoint -Name "Startup tries to delete Space" -Method "DELETE" -Url "/api/spaces/$spaceId" -Token $startupToken -ExpectedStatus 403 -Body ""
    Test-Endpoint -Name "Owner deletes Space" -Method "DELETE" -Url "/api/spaces/$spaceId" -Token $ownerToken -ExpectedStatus 204 -Body ""
    Test-Endpoint -Name "Public tries to get deleted space" -Method "GET" -Url "/api/spaces/$spaceId" -Token "" -ExpectedStatus 404 -Body ""
}

Write-Host "`n================================================"
Write-Host "  RESULTS: PASSED=$pass  FAILED=$fail"
Write-Host "================================================"
