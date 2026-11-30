# 一键启动：MySQL + 后端 + 前端静态服务
# 用法：.\scripts\start-all.cmd
# 已在运行的服务会跳过，不会重复拉起。
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$tools = Join-Path $root '.tools'
$logs = Join-Path $tools 'logs'
New-Item -ItemType Directory -Force -Path $logs | Out-Null

. (Join-Path $PSScriptRoot 'load-env.ps1')

# ---- 可按本机情况调整 ----
$mysqlHome = 'E:\php\phpstudy_pro\Extensions\MySQL8.0.12'
$mysqlPort = if ($env:DB_PORT) { [int]$env:DB_PORT } else { 3306 }
$backendPort = if ($env:SERVER_PORT) { [int]$env:SERVER_PORT } else { 8080 }
$webPort = 5180

function Test-Port {
    param([int]$Port)
    return [bool](netstat -ano | Select-String ":$Port\s+.*LISTENING")
}

function Wait-Port {
    param([int]$Port, [int]$TimeoutSeconds)
    for ($i = 0; $i -lt $TimeoutSeconds; $i++) {
        if (Test-Port $Port) { return $true }
        Start-Sleep -Seconds 1
    }
    return $false
}

function Resolve-Java {
    if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
        return (Join-Path $env:JAVA_HOME 'bin\java.exe')
    }
    foreach ($candidate in @(
            'C:\Program Files\Eclipse Adoptium\jdk-21.0.13.9-hotspot',
            'E:\pytest\PyCharm Community Edition 2025.1.3.1\jbr')) {
        if (Test-Path (Join-Path $candidate 'bin\java.exe')) {
            return (Join-Path $candidate 'bin\java.exe')
        }
    }
    throw '未找到 JDK，请设置 JAVA_HOME'
}

Write-Host '=== 1/3 数据库 ===' -ForegroundColor Cyan
if (Test-Port $mysqlPort) {
    Write-Host "  已在运行（端口 $mysqlPort）" -ForegroundColor Green
} elseif (-not (Test-Path (Join-Path $mysqlHome 'bin\mysqld.exe'))) {
    Write-Host "  未找到 MySQL：$mysqlHome" -ForegroundColor Yellow
    Write-Host '  请先用 phpstudy 面板启动数据库，或修改本脚本里的 $mysqlHome' -ForegroundColor Yellow
} else {
    Write-Host "  启动 MySQL 8.0.12（端口 $mysqlPort）..."
    Start-Process -FilePath (Join-Path $mysqlHome 'bin\mysqld.exe') `
        -ArgumentList @('--defaults-file=E:\php\phpstudy_pro\Extensions\MySQL8.0.12\my.ini', "--port=$mysqlPort", '--console') `
        -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $logs 'mysql.out.log') `
        -RedirectStandardError (Join-Path $logs 'mysql.err.log')
    if (Wait-Port $mysqlPort 40) { Write-Host '  OK' -ForegroundColor Green }
    else { Write-Host '  启动超时，请查看 .tools\logs\mysql.err.log' -ForegroundColor Red }
}

Write-Host '=== 2/3 后端 ===' -ForegroundColor Cyan
if (Test-Port $backendPort) {
    Write-Host "  已在运行（端口 $backendPort）" -ForegroundColor Green
} else {
    Write-Host "  启动后端（端口 $backendPort），首次需编译，请稍候..."
    Start-Process -FilePath 'cmd.exe' -ArgumentList @('/c', ".\scripts\dev-backend.cmd") `
        -WorkingDirectory $root -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $logs 'backend.out.log') `
        -RedirectStandardError (Join-Path $logs 'backend.err.log')
    if (Wait-Port $backendPort 180) { Write-Host '  OK' -ForegroundColor Green }
    else { Write-Host '  启动超时，请查看 .tools\logs\backend.out.log' -ForegroundColor Red }
}

Write-Host '=== 3/3 前端 ===' -ForegroundColor Cyan
if (Test-Port $webPort) {
    Write-Host "  已在运行（端口 $webPort）" -ForegroundColor Green
} else {
    $java = Resolve-Java
    # 优先用版本库里的 Serve.java（已支持 /sse 流式反代），旧环境回落到 .tools
    $serve = Join-Path $PSScriptRoot 'Serve.java'
    if (-not (Test-Path $serve)) {
        $serve = Join-Path $tools 'Serve.java'
    }
    if (-not (Test-Path $serve)) {
        Write-Host "  未找到 $serve，跳过前端" -ForegroundColor Yellow
    } else {
        Write-Host "  启动前端静态服务（端口 $webPort）..."
        Start-Process -FilePath $java `
            -ArgumentList @($serve, "$webPort",
                (Join-Path $root 'mobile-web\dist'),
                (Join-Path $root 'admin-web\dist')) `
            -WorkingDirectory $tools -WindowStyle Hidden `
            -RedirectStandardOutput (Join-Path $logs 'web.out.log') `
            -RedirectStandardError (Join-Path $logs 'web.err.log')
        if (Wait-Port $webPort 30) { Write-Host '  OK' -ForegroundColor Green }
        else { Write-Host '  启动超时，请查看 .tools\logs\web.err.log' -ForegroundColor Red }
    }
}

Write-Host ''
Write-Host '=== 访问地址 ===' -ForegroundColor Cyan
Write-Host "  移动端    http://127.0.0.1:$webPort/m/"
Write-Host "  管理后台  http://127.0.0.1:$webPort/admin/"
Write-Host "  健康检查  http://127.0.0.1:$backendPort/api/health"
Write-Host ''
Write-Host '测试账号（密码均为 123456）：' -ForegroundColor DarkGray
Write-Host '  owner1 业主   worker1 维修工   admin 客服   community1 社区' -ForegroundColor DarkGray
