# team3 EKS 배포 (main → classroom-main / namespace team3)

흐름: main에 코드 push → GitHub Actions `Deploy`가 테스트 → Jib으로 ECR `idea-support-server3:<커밋SHA>`·`latest` 업로드
→ 같은 job이 `apps/team3/kustomization.yaml`의 `newTag`를 커밋SHA로 바꾼 커밋을 배포 전용 브랜치 `deploy-team3`에 force-push
  (main은 ruleset protect-main 때문에 봇이 직접 커밋할 수 없음)
→ Argo CD `classroom-team3`(targetRevision: deploy-team3)가 변경을 감지해 team3 namespace의 spring을 새 이미지로 롤링 업데이트.

## 처음 한 번만 (PowerShell, context classroom-team3)

1) Secret 두 개 만들기 (값은 무작위, 화면에 출력하지 않음)

```powershell
function New-Rand([int]$n){ -join ((48..57)+(65..90)+(97..122) | Get-Random -Count $n | ForEach-Object {[char]$_}) }
$jwt = [Convert]::ToBase64String((1..64 | ForEach-Object { Get-Random -Maximum 256 }) -as [byte[]])
kubectl --context classroom-team3 -n team3 create secret generic mysql-auth `
  --from-literal=MYSQL_DATABASE=idea_support --from-literal=MYSQL_USER=idea_support `
  --from-literal=MYSQL_PASSWORD=(New-Rand 32) --from-literal=MYSQL_ROOT_PASSWORD=(New-Rand 40)
kubectl --context classroom-team3 -n team3 create secret generic spring-auth `
  --from-literal=JWT_SECRET=$jwt --from-literal=SHA_KEY=(New-Rand 32) `
  --from-literal=AES_KEY=(-join ((1..32) | ForEach-Object { '{0:x}' -f (Get-Random -Maximum 16) }))
```

2) Argo CD에 등록 (저장소 최상위 폴더에서)

```powershell
kubectl --context classroom-team3 apply -f deploy/classroom-eks/argocd/project-team3.yaml
kubectl --context classroom-team3 apply -f deploy/classroom-eks/argocd/application-team3.yaml
kubectl --context classroom-team3 get application classroom-team3 -n argocd
kubectl --context classroom-team3 get pods -n team3
```
