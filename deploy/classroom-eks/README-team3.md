# team3 main 배포 (main → classroom-main / namespace team3)

흐름: main에 코드 push → GitHub Actions `Deploy`가 테스트 → Jib으로 `docker.minq.live/team3/idea-support-server:main-<커밋SHA>`·`main` 업로드 (시크릿 `REGISTRY_USER`, `REGISTRY_PASSWORD`)
→ 같은 job이 `apps/team3/kustomization.yaml`의 `newTag`를 `main-<커밋SHA>`로 바꾼 커밋을 배포 전용 브랜치 `deploy-team3`에 force-push
  (main은 ruleset protect-main 때문에 봇이 직접 커밋할 수 없음)
→ Argo CD `classroom-team3`(targetRevision: deploy-team3)가 변경을 감지해 team3 namespace의 spring을 새 이미지로 롤링 업데이트.

2026-12-03부터 `classroom-main`은 EKS가 아니라 학교 서버 `https://k8s.minq.live`에 있고, 이미지 창고도 ECR 대신 dev와 같은 `docker.minq.live`를 쓴다.

## kubectl 접속 주소 바꾸기 (각자 PC, 한 번만)

12주차에 연결해 둔 경우:

```powershell
kubectl config set-cluster arn:aws:eks:ap-southeast-2:950177940921:cluster/classroom-main --server=https://k8s.minq.live
kubectl config unset clusters.arn:aws:eks:ap-southeast-2:950177940921:cluster/classroom-main.certificate-authority-data
```

처음 연결하거나 kubeconfig를 지운 경우 (`aws configure --profile classroom-team3`로 조회용 키 먼저 등록):

```powershell
kubectl config set-cluster classroom-main --server=https://k8s.minq.live
kubectl config set-credentials classroom-team3 --exec-api-version=client.authentication.k8s.io/v1beta1 --exec-command=aws --exec-arg=eks --exec-arg=get-token --exec-arg=--region --exec-arg=ap-southeast-2 --exec-arg=--cluster-name --exec-arg=classroom-main --exec-env=AWS_PROFILE=classroom-team3
kubectl config set-context classroom-team3 --cluster=classroom-main --user=classroom-team3
```

확인: `kubectl --context classroom-team3 get pods -n team3` 에서 `mysql-0`, `spring-...`이 보이면 된다.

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
