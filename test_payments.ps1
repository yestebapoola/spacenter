$BASE = "http://localhost:8080"
$MOCK_SECRET = "rzp_test_mocksecret"

function Test-Endpoint {
    param([string]$Name, [string]$Method, [string]$Url, [string]$Token, [int]$ExpectedStatus, [string]$Body, [hashtable]$HeadersParams)
    $headers = @{ "Content-Type" = "application/json" }
    if ($Token) { $headers["Authorization"] = "Bearer $Token" }
    if ($HeadersParams) { 
        foreach ($k in $HeadersParams.Keys) { $headers[$k] = $HeadersParams[$k] }
    }
    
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

# Function to generate HMAC SHA256 signature for test
function Get-HmacSha256($message, $secret) {
    $hmacsha = New-Object System.Security.Cryptography.HMACSHA256
    $hmacsha.key = [Text.Encoding]::ASCII.GetBytes($secret)
    $signature = $hmacsha.ComputeHash([Text.Encoding]::ASCII.GetBytes($message))
    return ($signature | ForEach-Object { $_.ToString("x2") }) -join ''
}

Write-Host "`n--- GETTING TOKENS ---"
$ownerToken = (Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body (@{ "email" = "alice@spacentra.com"; "password" = "password123" } | ConvertTo-Json)).Content | ConvertFrom-Json | Select-Object -ExpandProperty token
$startupToken = (Invoke-WebRequest -Uri "$BASE/auth/login" -Method POST -Headers @{"Content-Type"="application/json"} -Body (@{ "email" = "bob@startup1.com"; "password" = "password123" } | ConvertTo-Json)).Content | ConvertFrom-Json | Select-Object -ExpandProperty token

Write-Host "`n--- SETUP: CREATE SPACE ---"
$spaceBody = @{ "name" = "Payment Space"; "address" = "A"; "location" = @{ "lat" = 1.0; "lng" = 1.0 }; "totalCapacity" = 10; "ratePerDay" = 10.0; "ratePerMonth" = 100.0; "facilities" = @() } | ConvertTo-Json
$s1Id = (Test-Endpoint -Name "Create Space" -Method "POST" -Url "/api/spaces" -Token $ownerToken -ExpectedStatus 200 -Body $spaceBody | ConvertFrom-Json).id

$today = (Get-Date)

Write-Host "`n--- SCENARIO 1: DIRECT BOOKING & PAYMENT ---"
$b1Id = (Test-Endpoint -Name "Create Booking (PENDING_PAYMENT)" -Method "POST" -Url "/api/bookings/direct" -Token $startupToken -ExpectedStatus 200 -Body (@{ "spaceId" = $s1Id; "seatsBooked" = 1; "startDate" = $today.ToString("yyyy-MM-dd"); "endDate" = $today.AddMonths(1).ToString("yyyy-MM-dd") } | ConvertTo-Json) | ConvertFrom-Json).id

$order1 = Test-Endpoint -Name "Create Payment Order" -Method "POST" -Url "/api/payments/create-order" -Token $startupToken -ExpectedStatus 200 -Body (@{ "bookingId" = $b1Id } | ConvertTo-Json) | ConvertFrom-Json
$gatewayOrderId1 = $order1.gatewayOrderId
$gatewayPaymentId1 = "pay_test_" + (Get-Random)
$sig1 = Get-HmacSha256 -message "$gatewayOrderId1|$gatewayPaymentId1" -secret $MOCK_SECRET

Test-Endpoint -Name "Verify Payment (CARD)" -Method "POST" -Url "/api/payments/verify" -Token $startupToken -ExpectedStatus 200 -Body (@{ "gatewayOrderId" = $gatewayOrderId1; "gatewayPaymentId" = $gatewayPaymentId1; "signature" = $sig1; "method" = "CARD" } | ConvertTo-Json) | Out-Null

$booking1 = Test-Endpoint -Name "Check Booking Status (ACTIVE)" -Method "GET" -Url "/api/bookings/$b1Id" -Token $ownerToken -ExpectedStatus 200 | ConvertFrom-Json
if ($booking1.status -eq "ACTIVE") { Write-Host "[PASS] Booking is ACTIVE" -ForegroundColor Green } else { Write-Host "[FAIL] Booking is $($booking1.status)" -ForegroundColor Red }

Write-Host "`n--- SCENARIO 2: NEGOTIATED BOOKING & WEBHOOK PAYMENT ---"
$inqId = (Test-Endpoint -Name "Submit Inquiry" -Method "POST" -Url "/api/inquiries" -Token $startupToken -ExpectedStatus 200 -Body (@{ "spaceId" = $s1Id; "message" = "Negotiate?" } | ConvertTo-Json) | ConvertFrom-Json).id
Test-Endpoint -Name "Counter Inquiry" -Method "PUT" -Url "/api/inquiries/$inqId" -Token $ownerToken -ExpectedStatus 200 -Body (@{ "status" = "COUNTERED"; "message" = "Sure" } | ConvertTo-Json) | Out-Null
Test-Endpoint -Name "Accept Inquiry" -Method "PUT" -Url "/api/inquiries/$inqId" -Token $startupToken -ExpectedStatus 200 -Body (@{ "status" = "ACCEPTED" } | ConvertTo-Json) | Out-Null

$b2Id = (Test-Endpoint -Name "Create Booking From Inquiry" -Method "POST" -Url "/api/bookings/inquiry/$inqId" -Token $startupToken -ExpectedStatus 200 -Body (@{ "spaceId" = $s1Id; "seatsBooked" = 1; "startDate" = $today.ToString("yyyy-MM-dd"); "endDate" = $today.AddMonths(1).ToString("yyyy-MM-dd") } | ConvertTo-Json) | ConvertFrom-Json).id

$order2 = Test-Endpoint -Name "Create Payment Order 2" -Method "POST" -Url "/api/payments/create-order" -Token $startupToken -ExpectedStatus 200 -Body (@{ "bookingId" = $b2Id } | ConvertTo-Json) | ConvertFrom-Json
$gatewayOrderId2 = $order2.gatewayOrderId
$gatewayPaymentId2 = "pay_test_apple_" + (Get-Random)

$webhookPayload = @{ "event" = "payment.captured"; "payload" = @{ "payment" = @{ "entity" = @{ "id" = $gatewayPaymentId2; "order_id" = $gatewayOrderId2 } } } } | ConvertTo-Json -Depth 5 -Compress
$webhookSig = Get-HmacSha256 -message $webhookPayload -secret $MOCK_SECRET

Test-Endpoint -Name "Trigger Webhook (APPLE_PAY)" -Method "POST" -Url "/api/payments/webhook" -Token "" -ExpectedStatus 200 -Body $webhookPayload -HeadersParams @{ "X-Razorpay-Signature" = $webhookSig } | Out-Null

$booking2 = Test-Endpoint -Name "Check Booking Status 2 (ACTIVE)" -Method "GET" -Url "/api/bookings/$b2Id" -Token $ownerToken -ExpectedStatus 200 | ConvertFrom-Json
if ($booking2.status -eq "ACTIVE") { Write-Host "[PASS] Booking is ACTIVE" -ForegroundColor Green } else { Write-Host "[FAIL] Booking is $($booking2.status)" -ForegroundColor Red }
