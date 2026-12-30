param([int]$Port=8080, [switch]$ExpectFallback)
$ErrorActionPreference='Stop'
$base="http://127.0.0.1:$Port/api"
$password=$env:ECHO_ADMIN_PASSWORD
if(!$password){
    $path=Join-Path $PSScriptRoot '../.runtime/rest-local.json'
    if(Test-Path $path){$password=(Get-Content -LiteralPath $path -Raw | ConvertFrom-Json).ECHO_ADMIN_PASSWORD}
}
if(!$password){throw 'Set ECHO_ADMIN_PASSWORD before running the demo check.'}
$headers=@{}
function Post([string]$path,[hashtable]$body){
    $bytes=[Text.Encoding]::UTF8.GetBytes(($body | ConvertTo-Json -Compress))
    Invoke-RestMethod "$base/$path" -Method Post -Headers $headers -Body $bytes -ContentType 'application/json; charset=utf-8' -TimeoutSec 48
}
$session=Post 'auth/login' @{username='admin';password=$password}
$headers.Authorization='Bearer '+$session.token
if(!$ExpectFallback){$index=Post 'policies/index' @{}}
$created=Post 'tickets' @{
    orderId='EC-82001'; title='耳机无法开机，申请换货'; priority='NORMAL'
    detail='充电后仍无法开机。请核实当前订单、查询质量换货政策及这笔订单的历史售后，再告诉我需要准备的材料。'
}
$id=$created.ticket.id
$analysis=Post "tickets/$id/analyze" @{version=$created.ticket.version}
if($analysis.ticket.status -ne 'REVIEW'){throw "TK-$id has not reached review"}
if($ExpectFallback){
    if($analysis.analysis.mode -ne '模型回退' -or $analysis.analysis.retrieval -ne 'BM25'){throw "TK-$id did not use the fallback"}
}else{
    if($analysis.analysis.mode -ne '模型生成' -or $analysis.analysis.retrieval -ne 'Milvus' -or
        $analysis.analysis.intent -ne '质量换货' -or 'KB-002' -notin $analysis.analysis.citations.id){
        throw "TK-$id live analysis failed: $($analysis.analysis.mode) / $($analysis.analysis.retrieval) / $($analysis.analysis.checks -join ' | ')"
    }
    foreach($name in 'lookup_current_order','search_policies','search_ticket_history'){
        if(!($analysis.analysis.checks | Where-Object {$_ -like "$name *"})){throw "TK-$id missing tool $name"}
    }
}
$done=Post "tickets/$id/approve" @{version=$analysis.ticket.version;note='合成工单联调：客服已复核处理建议。'}
if($done.ticket.status -ne 'DONE' -or $done.events.Count -ne 3){throw "TK-$id audit incomplete"}
[pscustomobject]@{ticket="TK-$id";status=$done.ticket.status;mode=$done.analysis.mode;intent=$done.analysis.intent
    retrieval=$done.analysis.retrieval;indexed=$index.count; checks=$done.analysis.checks; citations=$done.analysis.citations.id
} | ConvertTo-Json -Depth 4
