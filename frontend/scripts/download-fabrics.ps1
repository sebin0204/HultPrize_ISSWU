# Downloads the 9 fabric photos (Pexels, free to use incl. commercial) into frontend/public/fabrics/.
# Run from the repo root in PowerShell:  powershell -ExecutionPolicy Bypass -File frontend/scripts/download-fabrics.ps1
$ErrorActionPreference = 'Stop'
$dir = Join-Path $PSScriptRoot '..\public\fabrics'
New-Item -ItemType Directory -Force $dir | Out-Null
$photos = [ordered]@{
  wool = 6630895
  linen = 30618181
  acrylic = 7827450
  spandex = 3731097
  angora = 6044220
  brushed = 30399251
  polyester = 459486
  rayon = 6653659
  nylon = 7232396
}
foreach ($name in $photos.Keys) {
  $id = $photos[$name]
  $url = "https://images.pexels.com/photos/$id/pexels-photo-$id.jpeg?auto=compress&cs=tinysrgb&w=600&h=600&fit=crop"
  Invoke-WebRequest -Uri $url -OutFile (Join-Path $dir "$name.jpg") -UserAgent "Mozilla/5.0"
  Write-Host "OK $name.jpg"
}
