# ACADEMIA PRO - 학사 시간표 관리 시스템

ACADEMIA PRO는 현대 교육 기관을 위한 최첨단 학사 시간표 관리 플랫폼입니다. 프리미엄 UI/UX와 강력한 백엔드 로직을 통해 실시간 시간표 관리, 교사 중심 뷰, 포괄적인 변경 추적 기능을 제공합니다.

## 주요 기능

- **프리미엄 UI/UX**: 카드 기반 그리드 레이아웃, 호버 애니메이션, 다크 모드 사이드바를 갖춘 고급 대시보드
- **교사 포털**: 개별 교사별로 모든 클래스에 걸쳐 집계된 맞춤형 시간표 조회
- **마스터 대시보드**: 역할 기반 접근 제어(RBAC)와 안전한 관리자 제어 기능
- **고급 스케줄링**: 원클릭 교체, 실시간 과목/교사 편집, 자동 충돌 방지
- **감사 로깅**: 모든 시간표 변경 내역에 대한 포괄적 추적
- **Excel 연동**: Excel(XLSX)을 통한 원활한 대량 가져오기 및 내보내기
- **인쇄 최적화**: PDF 생성 기능을 통한 고품질 시간표 출력

## 기술 스택

### Backend
- **프레임워크**: Spring Boot 3.2.5
- **언어**: Java 17
- **데이터 접근**: Spring Data JPA
- **데이터베이스**: H2 (데모용), PostgreSQL/MySQL (프로덕션)
- **파일 처리**: Apache POI (Excel)

### Frontend
- **프레임워크**: React 18
- **빌드 도구**: Vite
- **스타일링**: Vanilla CSS (프리미엄 디자인 시스템)
- **폰트**: Inter & Pretendard

## 시작하기

### Backend (Spring Boot)
```bash
# Java 17 및 Maven 필요
mvn spring-boot:run
```

### Frontend (React)
```bash
npm install
npm run dev
```

## 기술적 특징

- **Spring Boot 3.2.5** - 최신 Jakarta EE 기반 안정적인 백엔드
- **React 18** - 최신 Concurrent Mode 기능 활용
- **Vite 8** - 초고속 HMR(Hot Module Replacement)
- **Apache POI** - 엑셀 파일 가져오기/내보내기
- **H2 데이터베이스** - 임베디드 모드로 별도 DB 설치 불필요

## 라이선스

MIT License
