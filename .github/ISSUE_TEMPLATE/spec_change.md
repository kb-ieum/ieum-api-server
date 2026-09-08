---
name: "\U0001F4CB 명세 변경 (노션 → 레포 docs 반영)"
about: 노션 「이음 서비스 명세」가 바뀌어서 레포의 docs/도 맞춰야 할 때
title: "[SPEC] "
labels: spec-change
---

## 바뀐 노션 페이지
<!-- 링크 + 무엇이 어떻게 바뀌었는지 한 줄 요약 -->
- 

## 바뀐 이유 / 최종 결정


## 영향받는 레포 문서
<!-- 해당하는 항목을 체크하고, 이 이슈를 연 사람(=노션을 수정한 사람)이 직접 고쳐서 PR을 낸다 -->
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
- **노션 수정자 본인이 이 이슈를 열고, 레포 `docs/` 반영까지 책임진다.**
- 저장소 안의 `docs/`와 노션이 어긋나면 노션이 팀의 합의본이다 — `docs/`를 노션에 맞춘 뒤에 코드를 고친다 (README 참고).
- 리뷰어는 이 이슈가 닫히기 전에 체크된 문서가 실제로 갱신됐는지 확인한다.
