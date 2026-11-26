$baseUrl = "http://localhost/routemapBE/public/api"

# 1. Login to get auth token
$loginBody = @{
    email = "arjun@routemate.dev"
    password = "password123"
} | ConvertTo-Json

$loginRes = Invoke-RestMethod -Uri "$baseUrl/auth/login" -Method Post -Body $loginBody -ContentType "application/json"
$token = $loginRes.data.token
Write-Host "Logged in successfully. User ID: $($loginRes.data.user.id)" -ForegroundColor Green

$headers = @{
    "Authorization" = "Bearer $token"
    "Content-Type" = "application/json"
}

# --- TEST 1: Distance from current location to Bangalore ---
Write-Host "`n=== TEST 1: Distance from current location to Bangalore ===" -ForegroundColor Cyan
$body1 = @{
    query = "What is the distance from my current location to Bangalore?"
    current_lat = 13.0827
    current_lng = 80.2707
    current_city = "Chennai"
} | ConvertTo-Json

$res1 = Invoke-RestMethod -Uri "$baseUrl/ai/ask" -Method Post -Headers $headers -Body $body1
Write-Host "Intent: $($res1.data.intent)" -ForegroundColor Yellow
Write-Host "Message Preview:`n$($res1.data.message)" -ForegroundColor Gray
if ($res1.data.intent -eq "DISTANCE_CALCULATION" -and $res1.data.message -like "*km*") {
    Write-Host "TEST 1 PASSED!" -ForegroundColor Green
} else {
    Write-Host "TEST 1 FAILED!" -ForegroundColor Red
}

# --- TEST 2: Suggest the best riders ---
Write-Host "`n=== TEST 2: Suggest the best riders ===" -ForegroundColor Cyan
$body2 = @{
    query = "Suggest the best riders."
} | ConvertTo-Json

$res2 = Invoke-RestMethod -Uri "$baseUrl/ai/ask" -Method Post -Headers $headers -Body $body2
Write-Host "Intent: $($res2.data.intent)" -ForegroundColor Yellow
Write-Host "Message Preview:`n$($res2.data.message)" -ForegroundColor Gray
if ($res2.data.intent -eq "FIND_PARTNERS" -and $res2.data.message -like "*Compatible RouteMate Riders*") {
    Write-Host "TEST 2 PASSED!" -ForegroundColor Green
} else {
    Write-Host "TEST 2 FAILED!" -ForegroundColor Red
}

# --- TEST 3: Best places to visit this winter ---
Write-Host "`n=== TEST 3: Best places to visit this winter ===" -ForegroundColor Cyan
$body3 = @{
    query = "Best places to visit this winter."
} | ConvertTo-Json

$res3 = Invoke-RestMethod -Uri "$baseUrl/ai/ask" -Method Post -Headers $headers -Body $body3
Write-Host "Intent: $($res3.data.intent)" -ForegroundColor Yellow
Write-Host "Message Preview:`n$($res3.data.message)" -ForegroundColor Gray
if ($res3.data.intent -eq "SEASONAL_RECOMMENDATIONS" -and $res3.data.message -like "*Winter*") {
    Write-Host "TEST 3 PASSED!" -ForegroundColor Green
} else {
    Write-Host "TEST 3 FAILED!" -ForegroundColor Red
}

# --- TEST 4: Fuel calculation for 600 km with 30 km/litre mileage ---
Write-Host "`n=== TEST 4: Fuel calculation for 600 km with 30 km/litre mileage ===" -ForegroundColor Cyan
$body4 = @{
    query = "How much fuel do I need for 600 km with 30 km/litre mileage?"
} | ConvertTo-Json

$res4 = Invoke-RestMethod -Uri "$baseUrl/ai/ask" -Method Post -Headers $headers -Body $body4
Write-Host "Intent: $($res4.data.intent)" -ForegroundColor Yellow
Write-Host "Message Preview:`n$($res4.data.message)" -ForegroundColor Gray
if ($res4.data.intent -eq "FUEL_CALCULATION" -and $res4.data.message -like "*20 Litres*") {
    Write-Host "TEST 4 PASSED! (Math verified: 600 km / 30 km/L = 20 Litres)" -ForegroundColor Green
} else {
    Write-Host "TEST 4 FAILED!" -ForegroundColor Red
}

# --- TEST 5: Follow-up 'What about fuel?' in conversation ---
Write-Host "`n=== TEST 5: Follow-up 'What about fuel?' in conversation ===" -ForegroundColor Cyan
$body5a = @{
    query = "Plan a motorcycle trip from Chennai to Ooty"
} | ConvertTo-Json

$res5a = Invoke-RestMethod -Uri "$baseUrl/ai/ask" -Method Post -Headers $headers -Body $body5a
$convId = $res5a.data.conversation_id
Write-Host "Session created with ID: $convId. Intent: $($res5a.data.intent)" -ForegroundColor Yellow

$body5b = @{
    query = "What about fuel?"
    conversation_id = $convId
} | ConvertTo-Json

$res5b = Invoke-RestMethod -Uri "$baseUrl/ai/ask" -Method Post -Headers $headers -Body $body5b
Write-Host "Follow-up Intent: $($res5b.data.intent)" -ForegroundColor Yellow
Write-Host "Message Preview:`n$($res5b.data.message)" -ForegroundColor Gray
if ($res5b.data.intent -eq "FUEL_CALCULATION" -and $res5b.data.message -like "*Fuel Calculation*") {
    Write-Host "TEST 5 PASSED!" -ForegroundColor Green
} else {
    Write-Host "TEST 5 FAILED!" -ForegroundColor Red
}
