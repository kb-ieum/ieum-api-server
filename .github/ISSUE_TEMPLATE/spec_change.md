---
name: "\U0001F4CB 명세 변경 (ieum-spec 반영)"
about: 공통 계약(ieum-spec/shared/)이나 이 저장소 docs/ 를 고쳐야 할 때
title: "[SPEC] "
labels: spec-change
---

## 무엇이 어긋났나
<!-- 코드·문서 어디가 / 정본 어느 절과 / 어떻게 다른지 -->
- 

## 바뀐 이유 / 최종 결정


## 영향받는 레포 문서
<!-- ★ ieum-spec/shared/* 항목이 체크되면 그건 이 저장소가 아니라 kb-algorithm-study/ieum-spec 에 별도 PR 이다 -->
- [ ] `docs/00-start-here.md`
- [ ] `ieum-spec/shared/01-product-context.md`
- [ ] `ieum-spec/shared/02-glossary-and-ids.md`
- [ ] `ieum-spec/shared/03-api-contract.md`
- [ ] `ieum-spec/shared/04-endpoints.md`
- [ ] `ieum-spec/shared/05-next-data-schemas.md`
- [ ] `ieum-spec/shared/06-actions-and-fields.md`
- [ ] `docs/backend/10-channel-visit-rules.md`
- [ ] `ieum-spec/shared/07-constants.md`
- [ ] `ieum-spec/shared/08-scope-and-mocks.md`
- [ ] `ieum-spec/shared/09-policies.md`
- [ ] `docs/backend/01~09-*.md`
- [ ] 코드 (엔티티 / DTO / `application.yaml` 등) — 영향이 있으면 별도 구현 이슈/PR로 분리해 이 이슈에 링크

## 규칙
- **값(와이어 포맷·enum·상수·경로·정책)의 정본은 `ieum-spec/shared/`다.** 코드·문서가 어긋나면 기본은 정본에 맞춘다.
- 정본 쪽이 틀렸다고 판단되면 **혼자 고치지 않는다** — `kb-algorithm-study/ieum-spec` 에 이슈를 열고 PR 을 낸 뒤, 머지되면 이 저장소를 맞춘다.
- 값이 바뀌었으면 `ieum-spec/notion-pages.md` 의 해당 노션 페이지도 확인한다 (git 밖이라 자동으로 안 잡힌다).
- 리뷰어는 이 이슈가 닫히기 전에 체크된 문서가 실제로 갱신됐는지 확인한다.
