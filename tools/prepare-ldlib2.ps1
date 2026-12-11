# 预处理 libs/ 里的 LDLib2 jar：去掉构建时写入的 Loom/Gradle 版本标记。
#
# 为什么：LDLib2 的 Fabric 版是用 Loom 1.19.2 + Gradle 9.8.0 打的，jar 的
# META-INF/MANIFEST.MF 里写着
#     Fabric-Loom-Version: 1.19.2
# Loom 把前置当依赖 remap 时会读这一行，发现"比我新"就直接失败：
#     Mod was built with a newer version of Loom (1.19.2), you are using Loom (1.11.8)
# 而 Loom 1.19.x 要 JVM 25 + Gradle 9.8+，本机是 Java 21，用不上。
#
# 这两行只是构建信息，运行时没有任何用途。只删它们，其余原样保留。
#
# 脚本是幂等的：重复跑只会重写一遍，不会二次破坏。
# 注意：重打包时必须用正斜杠做 zip 条目名，否则 JVM 找不到类
# （.NET 的 CreateFromDirectory 在 Windows 上会写成反斜杠，别用）。
#
# 用法：powershell -File tools/prepare-ldlib2.ps1

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$root = Split-Path -Parent $PSScriptRoot
$jars = Get-ChildItem (Join-Path $root 'libs') -Filter 'ldlib2-*.jar'
if (-not $jars) { throw 'libs/ 里没有 ldlib2-*.jar' }

$drop = @('Fabric-Loom-Version', 'Fabric-Gradle-Version')

foreach ($jarFile in $jars) {
    $jar = $jarFile.FullName
    $tmpJar = "$jar.tmp"
    if (Test-Path $tmpJar) { Remove-Item $tmpJar -Force }

    $src = [System.IO.Compression.ZipFile]::OpenRead($jar)
    try {
        $dst = [System.IO.Compression.ZipFile]::Open($tmpJar, 'Create')
        try {
            foreach ($entry in $src.Entries) {
                $name = $entry.FullName -replace '\\', '/'
                $new = $dst.CreateEntry($name, [System.IO.Compression.CompressionLevel]::Optimal)
                $new.LastWriteTime = $entry.LastWriteTime

                $in = $entry.Open()
                $out = $new.Open()
                try {
                    if ($name -eq 'META-INF/MANIFEST.MF') {
                        $reader = New-Object System.IO.StreamReader($in, [System.Text.Encoding]::UTF8)
                        $text = $reader.ReadToEnd()
                        $reader.Dispose()
                        $kept = $text -split "`r?`n" | Where-Object {
                            $key = ($_ -split ':', 2)[0].Trim()
                            $key -and ($drop -notcontains $key)
                        }
                        $bytes = [System.Text.Encoding]::UTF8.GetBytes(($kept -join "`r`n") + "`r`n")
                        $out.Write($bytes, 0, $bytes.Length)
                    }
                    else {
                        $in.CopyTo($out)
                    }
                }
                finally {
                    $out.Dispose()
                    $in.Dispose()
                }
            }
        }
        finally {
            $dst.Dispose()
        }
    }
    finally {
        $src.Dispose()
    }

    Move-Item $tmpJar $jar -Force
    Write-Host ("已处理 {0}（{1:N2} MB）" -f $jarFile.Name, ($jarFile.Length / 1MB))
}
