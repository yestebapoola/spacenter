
$BASE = "http://localhost:8080"
$pass = 0
$fail = 0
$results = @()

function Test-API {
    param([string]$Name,[string]$Method,[string]$Url,[string]$Body="",[string]$Token="",[int]$ExpectStatus)
    $headers = @{ "Content-Type" = "application/json" }
    if ($Token -ne "") { $headers["Authorization"] = "Bearer $Token" }
    try {
        $params = @{ Uri=$Url; Method=$Method; Headers=$headers; ErrorAction="Stop" }
        if ($Body -ne "") { $params["Body"] = $Body }
        $resp = Invoke-WebRequest @params
        $status = [int]$resp.StatusCode
    } catch {
        $status = [int]$_.Exception.Response.StatusCode
    }
    $ok = ($status -eq $ExpectStatus)
    $icon = if ($ok) { "PASS" } else { "FAIL" }
    $color = if ($ok) { "Green" } else { "Red" }
    Write-Host "[$icon] [got:$status exp:$ExpectStatus] $Name" -ForegroundColor $color
    $script:results += [PSCustomObject]@{Name=$Name;Expected=$ExpectStatus;Got=$status;Pass=$ok}
    if ($ok) { $script:pass++ } else { $script:fail++ }
}

function Get-Token {
    param([string]$Email,[string]$Password)
    try {
        $b = '{"email":"' + $Email + '","password":"' + $Password + '"}'
        $resp = Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body $b -ErrorAction Stop
        return ($resp.Content | ConvertFrom-Json).token
    } catch { return "" }
}

Write-Host ""
Write-Host "================================================" -ForegroundColor Cyan
Write-Host "  SPACENTRA BACKEND - FULL API TEST SUITE" -ForegroundColor Cyan
Write-Host "================================================" -ForegroundColor Cyan

# PHASE 1: SIGNUP
Write-Host "`n--- PHASE 1: SIGNUP ---" -ForegroundColor Yellow
Test-API "Signup OWNER Alice" POST "$BASE/auth/signup" '{"name":"Alice Owner","email":"alice@spacentra.com","password":"password123","role":"OWNER","phone":"9000000001"}' "" 200
Test-API "Signup STARTUP Bob" POST "$BASE/auth/signup" '{"name":"Bob Startup","email":"bob@startup1.com","password":"password123","role":"STARTUP","phone":"9000000002"}' "" 200
Test-API "Signup FLOOR_MANAGER self (MUST FAIL 403)" POST "$BASE/auth/signup" '{"name":"Hacker","email":"hacker999@test.com","password":"hack123","role":"FLOOR_MANAGER","phone":"1111111111"}' "" 403
Test-API "Signup missing role (MUST FAIL 400)" POST "$BASE/auth/signup" '{"name":"NoRole","email":"norole999@test.com","password":"pass123","phone":"2222222222"}' "" 400
Test-API "Signup missing email (MUST FAIL 400)" POST "$BASE/auth/signup" '{"name":"NoEmail","password":"pass123","role":"OWNER","phone":"3333333333"}' "" 400

# PHASE 2: LOGIN
Write-Host "`n--- PHASE 2: LOGIN ---" -ForegroundColor Yellow
Test-API "Login OWNER Alice (200)" POST "$BASE/auth/login" '{"email":"alice@spacentra.com","password":"password123"}' "" 200
Test-API "Login STARTUP Bob (200)" POST "$BASE/auth/login" '{"email":"bob@startup1.com","password":"password123"}' "" 200
Test-API "Login wrong password (401)" POST "$BASE/auth/login" '{"email":"alice@spacentra.com","password":"WRONGPASSWORD"}' "" 401
Test-API "Login missing password (400)" POST "$BASE/auth/login" '{"email":"alice@spacentra.com"}' "" 400
Test-API "Login nonexistent user (401)" POST "$BASE/auth/login" '{"email":"nobody@test.com","password":"pass123"}' "" 401

# GET TOKENS
Write-Host "`n--- Getting Tokens ---" -ForegroundColor Yellow
$ownerToken = Get-Token "alice@spacentra.com" "password123"
$startupToken = Get-Token "bob@startup1.com" "password123"
$ownerStatus = if ($ownerToken -ne "") { "GOT TOKEN" } else { "FAILED" }
$startupStatus = if ($startupToken -ne "") { "GOT TOKEN" } else { "FAILED" }
$ownerColor = if ($ownerToken -ne "") { "Green" } else { "Red" }
$startupColor = if ($startupToken -ne "") { "Green" } else { "Red" }
Write-Host "  Owner token  : $ownerStatus" -ForegroundColor $ownerColor
Write-Host "  Startup token: $startupStatus" -ForegroundColor $startupColor

# PHASE 3: FLOOR MANAGER CREATION
Write-Host "`n--- PHASE 3: FLOOR MANAGER CREATION ---" -ForegroundColor Yellow
Test-API "Owner creates Floor Manager Charlie (200)" POST "$BASE/auth/create-floor-manager" '{"name":"Charlie Manager","email":"charlie@spacentra.com","password":"manager123","phone":"9000000003"}' $ownerToken 200
Test-API "STARTUP tries to create Floor Manager (403)" POST "$BASE/auth/create-floor-manager" '{"name":"FakeMgr","email":"fakemgr99@test.com","password":"fake123","phone":"9999999999"}' $startupToken 403
Test-API "No token tries to create Floor Manager (401)" POST "$BASE/auth/create-floor-manager" '{"name":"FakeMgr2","email":"fakemgr98@test.com","password":"fake123","phone":"8888888888"}' "" 401

$managerToken = Get-Token "charlie@spacentra.com" "manager123"
$managerStatus = if ($managerToken -ne "") { "GOT TOKEN" } else { "FAILED" }
$managerColor = if ($managerToken -ne "") { "Green" } else { "Red" }
Write-Host "  Manager token: $managerStatus" -ForegroundColor $managerColor
Test-API "Login FLOOR_MANAGER Charlie (200)" POST "$BASE/auth/login" '{"email":"charlie@spacentra.com","password":"manager123"}' "" 200

# PHASE 4: OWNER DASHBOARD
Write-Host "`n--- PHASE 4: OWNER DASHBOARD RBAC ---" -ForegroundColor Yellow
Test-API "Owner->owner dashboard (200)" GET "$BASE/api/owner/dashboard" "" $ownerToken 200
Test-API "Startup->owner dashboard (403)" GET "$BASE/api/owner/dashboard" "" $startupToken 403
Test-API "Manager->owner dashboard (403)" GET "$BASE/api/owner/dashboard" "" $managerToken 403
Test-API "No token->owner dashboard (401)" GET "$BASE/api/owner/dashboard" "" "" 401

# PHASE 5: STARTUP DASHBOARD
Write-Host "`n--- PHASE 5: STARTUP DASHBOARD RBAC ---" -ForegroundColor Yellow
Test-API "Startup->startup dashboard (200)" GET "$BASE/api/startup/dashboard" "" $startupToken 200
Test-API "Owner->startup dashboard (403)" GET "$BASE/api/startup/dashboard" "" $ownerToken 403
Test-API "Manager->startup dashboard (403)" GET "$BASE/api/startup/dashboard" "" $managerToken 403
Test-API "No token->startup dashboard (401)" GET "$BASE/api/startup/dashboard" "" "" 401

# PHASE 6: MANAGER DASHBOARD
Write-Host "`n--- PHASE 6: MANAGER DASHBOARD RBAC ---" -ForegroundColor Yellow
Test-API "Manager->manager dashboard (200)" GET "$BASE/api/manager/dashboard" "" $managerToken 200
Test-API "Owner->manager dashboard (403)" GET "$BASE/api/manager/dashboard" "" $ownerToken 403
Test-API "Startup->manager dashboard (403)" GET "$BASE/api/manager/dashboard" "" $startupToken 403
Test-API "No token->manager dashboard (401)" GET "$BASE/api/manager/dashboard" "" "" 401

# PHASE 7: COMMON DASHBOARD
Write-Host "`n--- PHASE 7: COMMON DASHBOARD RBAC ---" -ForegroundColor Yellow
Test-API "Owner->common dashboard (200)" GET "$BASE/api/common/dashboard" "" $ownerToken 200
Test-API "Startup->common dashboard (200)" GET "$BASE/api/common/dashboard" "" $startupToken 200
Test-API "Manager->common dashboard (200)" GET "$BASE/api/common/dashboard" "" $managerToken 200
Test-API "No token->common dashboard (401)" GET "$BASE/api/common/dashboard" "" "" 401

# FINAL REPORT
Write-Host ""
Write-Host "================================================" -ForegroundColor Cyan
Write-Host "  RESULTS: PASSED=$pass  FAILED=$fail  TOTAL=$($pass+$fail)" -ForegroundColor Cyan
if ($fail -eq 0) {
    Write-Host "  ALL $pass TESTS PASSED! System fully verified!" -ForegroundColor Green
} else {
    Write-Host "  FAILED TESTS:" -ForegroundColor Red
    $results | Where-Object { -not $_.Pass } | ForEach-Object {
        Write-Host "    FAIL: $($_.Name) [expected:$($_.Expected) got:$($_.Got)]" -ForegroundColor Red
    }
}
Write-Host "================================================" -ForegroundColor Cyan
