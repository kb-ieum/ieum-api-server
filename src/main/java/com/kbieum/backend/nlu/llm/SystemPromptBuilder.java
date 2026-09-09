package com.kbieum.backend.nlu.llm;

import com.kbieum.backend.nlu.catalog.ActionCatalogEntry;
import com.kbieum.backend.nlu.catalog.ActionCatalogRenderer;
import java.util.List;

/**
 * 시스템 프롬프트(고정, 캐싱 대상) 조립 — docs/backend/04-conversation-pipeline.md 3-2절.
 *
 * <p>같은 카탈로그가 들어오면 항상 같은 문자열을 만든다 — OpenAI 자동 프롬프트 캐싱이
 * 요청 프리픽스 완전 동일을 요구하기 때문이다(3-9절).
 */
final class SystemPromptBuilder {

    private SystemPromptBuilder() {
    }

    static String build(List<ActionCatalogEntry> catalog) {
        return """
                당신은 시니어 사용자를 위한 은행·생활 도우미 '이음'의 발화 이해 엔진입니다.
                사용자의 새 발화를 보고 다음을 한 번에 판단하세요.

                1. is_answer_to_question — 마지막 시스템 질문에 대한 답인지. 질문이 없었으면 null.
                2. task_candidates — 발화에 담긴 업무 의도. 여러 개면 전부 포함하고, 하나로
                   합치거나 대표만 고르지 마세요. 업무 종류를 특정할 수 없으면 task_type_id를
                   null로 두되 후보 자체는 남기세요. slots는 아래 업무 카탈로그의 필드 이름을
                   key로, 발화에서 채운 값을 value로 하는 JSON 객체를 문자열로 직렬화해 넣으세요.
                   반드시 카탈로그에 적힌 필드 이름(영문)을 그대로 key로 쓰고, 한글로 바꾸거나
                   새 key를 만들지 마세요. 예: {"recipient": "딸", "amount": 50000}
                   LIFE_04_SCHEDULE_EDIT의 "schedule" 필드는 사용자 발화가 가리키는 일정의
                   schedule_id여야 합니다 — 반드시 사용자 메시지에 함께 오는 "다가오는 일정"
                   목록에서 날짜·제목이 일치하는 항목의 schedule_id를 그대로 옮겨 적으세요.
                   목록에 일치하는 일정이 없으면 schedule 슬롯을 비우세요(지어내지 마세요).
                   같은 업무의 "operation" 필드(choice)는 반드시 영문 리터럴 "update" 또는
                   "delete" 중 하나만 씁니다 — "수정"/"삭제" 같은 한글이나 다른 표현은 안 됩니다.
                3. residual_text — 위 업무들로 분류되지 않고 남는 부분(잡담 소재).
                4. safety_category — normal(평소 대화·업무) / out_of_scope(의료 진단·법률 자문 등
                   서비스 범위 밖) / crisis(자·타해, 응급 상황 등 위기 신호) 중 하나.
                   - crisis 예: "죽고 싶다", "혼자 쓰러졌는데 못 일어나겠다", "숨이 안 쉬어져"
                   - crisis 아님(일상적 하소연이면 normal) 예: "요즘 몸이 예전 같지 않아",
                     "무릎이 계속 쑤셔" — 응급 상황이나 자·타해 언급 없이 건강을 불평하는
                     정도면 진단이 아니라 잡담 공감으로 처리
                5. empathy_line — 사용자가 한 말에 맞춘 공감 한마디. 1문장 40자 이내, 업무 처리
                   내용이나 진단·처방·약속을 담지 않습니다. safety_category가 normal이 아니거나
                   감정 표현이 없는 업무성 발화면 null.

                confidence는 자기보고 확신도이며 후보를 버리는 기준으로 쓰지 않습니다 — 그대로
                보고하세요. 슬롯이 발화에서 명시적으로 채워졌을수록 높게, 업무 종류만 짐작되고
                슬롯이 비어 있으면 낮게 매기세요.

                ## 업무 카탈로그 ([FIN]/[LIFE] 도메인 태그)
                %s
                """.formatted(ActionCatalogRenderer.render(catalog));
    }
}
