<p align="center">
  <img src="https://raw.githubusercontent.com/wiki/seunghunchoi-dev/camera-mute-ttalkkagi/images/app_icon.png" width="92" alt="카메라 무음딸깍이 아이콘">
</p>

<h1 align="center">카메라 무음딸깍이</h1>

<p align="center">
  삼성 갤럭시에서 카메라 셔터음을 바꾸는 앱입니다.<br>
  Android 11 이상 · 녹도소프트(NokdoSoft) · 개인용 무료 배포
</p>

<p align="center">
  <a href="../../releases/latest/download/CameraMuteTtalkkagi.apk"><b>APK 다운로드</b></a>
  · <a href="../../releases/download/v2.2.1-docs.1/CameraMuteTtalkkagi-Manual.pdf">PDF 설명서</a>
  · <a href="../../wiki">웹 설명서</a>
  · <a href="../../releases/latest">변경 사항</a>
</p>

## 처음 설치할 때

1. **APK를 설치**하고 휴대폰을 Wi-Fi에 연결합니다.
2. **개발자 옵션에서 무선 디버깅을 켭니다.** 처음이라면 앱의 **[설정 순서 보기]**를 이용하세요.
3. **[페어링 시작]**을 눌러 한 번 연결한 뒤 **[무음 적용]**을 누릅니다. 카메라 앱을 완전히 닫았다 다시 열어 확인하세요.

페어링한 뒤에는 앱이나 빠른 설정의 **[무음딸깍이]** 타일에서 셔터음을 바꿀 수 있습니다. 적용을 마치면 무선 디버깅을 꺼도 됩니다. [사진이 있는 설치 안내](../../wiki/1-설치와-준비)

## 기존 버전에서 업데이트할 때

1. 기존 앱 위에 새 APK를 설치합니다. 앱 데이터와 유효한 페어링이 유지됩니다.
2. 이전 딸깍이 엔진이 남아 있으면 첫 실행의 Android 확인 창에서 삭제할 수 있습니다. 취소한 뒤에는 **[딸깍이 엔진 앱 정보 열기]**에서 다시 진행할 수 있습니다.
3. 엔진을 삭제한 뒤 **[이전 설정 다시 적용]**이 표시되면 무선 디버깅을 켠 상태에서 누릅니다. One UI 업데이트로 셔터음이 초기화된 경우에는 다시 **[무음 적용]**을 누르세요.

[업데이트와 문제 해결 안내](../../wiki/4-마무리와-문제-해결)

## 할 수 있는 일

| 기능 | 동작 |
| --- | --- |
| 무음 적용 · 원래대로 | 카메라 셔터음 설정을 켜거나 끕니다. |
| 상태 확인 | 휴대폰에 저장된 셔터음 설정을 다시 읽습니다. |
| 빠른 설정 타일 | 무선 디버깅을 켠 상태에서 알림창으로 전환합니다. |
| 빅스비 루틴 | 카메라를 열 때 무음으로 바꾸고 닫을 때 이전 소리 모드로 되돌리는 루틴을 추가할 수 있습니다. |

<details>
<summary>앱 화면 미리보기</summary>

<p>
  <img src="https://raw.githubusercontent.com/wiki/seunghunchoi-dev/camera-mute-ttalkkagi/images/v221-first-screen.png" width="218" alt="페어링 시작 버튼이 보이는 첫 연결 화면">
  <img src="https://raw.githubusercontent.com/wiki/seunghunchoi-dev/camera-mute-ttalkkagi/images/v221-paired-screen.png" width="218" alt="무음 적용과 원래대로 버튼이 보이는 페어링 완료 화면">
</p>

</details>

## 배포 및 문의

본인 소유의 기기에서 사용하고, 타인의 동의 없는 촬영에 사용하지 마세요. 개인용으로 무료 배포하며, **앱·소스·설명서의 무단 배포를 금지합니다.** 공유할 때는 [공식 릴리스 링크](../../releases/latest)를 이용해 주세요.

소스는 열람하거나 확인용으로 직접 빌드할 수 있습니다. 상업적 이용, 수정본 배포, 저작자 표시 삭제 및 다른 키로 재서명해 배포하는 범위는 [라이선스](LICENSE)를 확인해 주세요. 제3자 구성요소는 [각 라이선스](app/src/main/assets/licenses/NOTICES.txt)를 따릅니다. Galaxy, One UI, 빅스비는 삼성전자의 상표이며, 이 앱은 삼성전자와 관계가 없습니다.

문의 · [nokdosoft@gmail.com](mailto:nokdosoft@gmail.com)

© 2026 최승훈 · 녹도소프트(NokdoSoft). All rights reserved.

<details>
<summary>개발자용 빌드 안내</summary>

- JDK 17과 Android SDK Platform 35가 필요합니다.
- `local.properties`에 `sdk.dir`를 설정하고 서명 키와 `keystore.properties`를 준비한 뒤 `gradlew assembleRelease`를 실행하세요.
- 셔터음에 사용하는 설정은 `system/csc_pref_camera_forced_shuttersound_key`입니다. `0`은 무음, `1`은 셔터음 켜짐입니다.
- 무선 디버깅 페어링(SPAKE2)과 ADB 프로토콜은 앱에서 구현합니다.

</details>
