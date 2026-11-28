$ErrorActionPreference = 'Stop'

$rootPath = Split-Path -Parent $MyInvocation.MyCommand.Path
$composePath = Join-Path $rootPath 'microservices\cqrs-compose.yaml'
$gatewayBase = 'http://localhost:8080'
$productBase = 'http://localhost:8081'

function Invoke-DemoRequest {
    param(
        [Parameter(Mandatory = $true)]
        [string]$Url,
        [ValidateSet('GET', 'POST')]
        [string]$Method = 'GET',
        [string]$Body
    )

    Write-Host "`n$Method $Url" -ForegroundColor Cyan
    try {
        if ($Method -eq 'POST') {
            $response = Invoke-WebRequest -UseBasicParsing -Uri $Url -Method Post `
                -ContentType 'application/json' -Body $Body -TimeoutSec 30
        } else {
            $response = Invoke-WebRequest -UseBasicParsing -Uri $Url -Method Get -TimeoutSec 30
        }

        Write-Host ("HTTP {0}" -f [int]$response.StatusCode)
        if ($response.Content) {
            Write-Host $response.Content
        }
    } catch {
        $httpResponse = $_.Exception.Response
        if ($null -eq $httpResponse) {
            Write-Host ("Aucune reponse HTTP: {0}" -f $_.Exception.Message) -ForegroundColor Yellow
            return
        }

        Write-Host ("HTTP {0}" -f [int]$httpResponse.StatusCode) -ForegroundColor Yellow
        if ($httpResponse -is [System.Net.HttpWebResponse]) {
            $reader = New-Object System.IO.StreamReader($httpResponse.GetResponseStream())
            $content = $reader.ReadToEnd()
            $reader.Dispose()
            if ($content) {
                Write-Host $content
            }
        }
    }
}

function Test-ServiceUnavailable {
    Write-Host 'Arrete toutes les instances Product Service avec Ctrl+C dans leurs terminaux.'
    Read-Host 'Quand elles sont arretees, appuie sur Entree'
    Invoke-DemoRequest -Url "$gatewayBase/product/api/products"
    Write-Host 'Attendu: HTTP 503. Redemarre ensuite Product Service.'
    Read-Host 'Apres le redemarrage, appuie sur Entree pour revenir au menu'
}

function Test-SlowResponse {
    Write-Host 'Product Service doit etre lance avec DEMO_FAULTS_ENABLED=true.'
    Write-Host 'Dans un terminal PowerShell a la racine du depot:'
    Write-Host '$env:DEMO_FAULTS_ENABLED = "true"'
    Write-Host '.\backend\mvnw -f .\microservices\pom.xml -pl product-service spring-boot:run'
    Read-Host 'Quand Product Service est pret, appuie sur Entree'
    Invoke-DemoRequest -Url "$productBase/api/demo/faults/slow?delayMs=6000"
    Write-Host 'Attendu: HTTP 504 apres environ 5 secondes.'
    Write-Host 'Cette route est desactivee si Product Service a ete lance sans DEMO_FAULTS_ENABLED=true.'
    Read-Host 'Appuie sur Entree pour revenir au menu'
}

function Test-UnknownProduct {
    Write-Host 'Ce test verifie un produit inconnu (404), pas une reponse JSON corrompue.'
    Invoke-DemoRequest -Url "$productBase/api/products/p-inconnu"
    Write-Host 'Attendu: HTTP 404.'
    Read-Host 'Appuie sur Entree pour revenir au menu'
}

function Test-FeignNetworkError {
    Write-Host 'Pour ce test, modifie temporairement ProductCatalogClient.java:'
    Write-Host '@FeignClient(name = "product-service", url = "http://localhost:9999")'
    Write-Host 'Redemarre ensuite facture-service. Le changement doit etre restaure apres le test.'
    Read-Host 'Quand Facture Service est pret avec cette adresse invalide, appuie sur Entree'

    $body = '{"fournisseurId":42,"detailsFacture":[{"productId":"p-1","qteCommandee":2,"prixUnitaire":1200.00,"pourcentageRemise":10}]}'
    Invoke-DemoRequest -Url "$gatewayBase/api/factures" -Method POST -Body $body

    Write-Host 'Attendu: HTTP 503. Restaure @FeignClient(name = "product-service") et redemarre Facture Service.'
    Read-Host 'Apres restauration, appuie sur Entree pour revenir au menu'
}

function Test-ProductDatabaseFailure {
    Write-Host 'La base mysql-products sera arretee pour un GET puis redemarree automatiquement.'
    try {
        docker compose -f $composePath stop mysql-products
        if ($LASTEXITCODE -ne 0) {
            throw 'Impossible d arreter mysql-products.'
        }

        Invoke-DemoRequest -Url "$productBase/api/products"
        Write-Host 'Attendu pendant la panne: HTTP 503.'
    } finally {
        docker compose -f $composePath start mysql-products
        if ($LASTEXITCODE -ne 0) {
            Write-Warning 'La base n a pas redemarre. Relance-la manuellement avec docker compose.'
        } else {
            docker compose -f $composePath ps mysql-products
        }
    }

    Read-Host 'Attends que MySQL soit healthy, puis appuie sur Entree pour revenir au menu'
}

while ($true) {
    Write-Host ''
    Write-Host '=== Demonstrations de resilience ==='
    Write-Host '1. Indisponibilite de Product Service'
    Write-Host '2. Temps de reponse depasse'
    Write-Host '3. Produit inconnu (reponse invalide)'
    Write-Host '4. Mauvaise adresse Feign (erreur reseau)'
    Write-Host '5. Base Product inaccessible'
    Write-Host '0. Quitter'

    $choice = Read-Host 'Choisis un scenario'
    switch ($choice) {
        '1' { Test-ServiceUnavailable }
        '2' { Test-SlowResponse }
        '3' { Test-UnknownProduct }
        '4' { Test-FeignNetworkError }
        '5' { Test-ProductDatabaseFailure }
        '0' { break }
        default { Write-Host 'Choix invalide.' -ForegroundColor Yellow }
    }

    if ($choice -eq '0') {
        break
    }
}
