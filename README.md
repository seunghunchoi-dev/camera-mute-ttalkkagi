<p align="center">
  <img src="https://raw.githubusercontent.com/wiki/seunghunchoi-dev/camera-mute-ttalkkagi/images/app_icon.png" width="110" alt="카메라 무음딸깍이 아이콘">
</p>

<h1 align="center">카메라 무음딸깍이</h1>

<p align="center">
  삼성 갤럭시의 <b>카메라 셔터음 강제 설정을 휴대폰만으로 해제</b>하는 안드로이드 앱<br>
  PC도 케이블도 루팅도 필요 없습니다. 처음 한 번만 설정하면 그 뒤로는 <b>버튼 한 번</b>으로 켜고 끕니다.
</p>

<p align="center">
  <b><a href="../../releases/latest">⬇ 다운로드</a></b> ·
  <b><a href="../../wiki">📖 사용설명서 (Wiki)</a></b> ·
  <b><a href="../../wiki/4-마무리와-문제-해결">🛠 문제 해결</a></b>
</p>

| 무음 켜고 끄기 | 딸깍이 엔진 설치됨 | 빠른 설정 버튼 |
|:---:|:---:|:---:|
| <img src="https://raw.githubusercontent.com/wiki/seunghunchoi-dev/camera-mute-ttalkkagi/images/19_23_muted.png" width="230"> | <img src="https://raw.githubusercontent.com/wiki/seunghunchoi-dev/camera-mute-ttalkkagi/images/18_41_engine_ok.png" width="230"> | <img src="https://raw.githubusercontent.com/wiki/seunghunchoi-dev/camera-mute-ttalkkagi/images/21_36_qs_add.png" width="230"> |

## 특징

- **휴대폰 단독** — 휴대폰에 들어 있는 '무선 디버깅' 기능으로 스스로 설정을 바꿉니다
- **터치 한 번** — 딸깍이 엔진을 한 번 설치하면 무선 디버깅 없이 앱 버튼이나 빠른 설정 [무음딸깍이] 버튼으로 바로 전환
- **자동 무음 유지** — 재시작이나 업데이트로 셔터음이 다시 켜지면 저절로 무음으로 돌려놓습니다
- **원래대로 되돌리기** — 언제든 셔터음을 원래 상태로 복구
- **빅스비 루틴 추가** — "카메라를 켜면 소리 모드 무음" 루틴을 '모드 및 루틴' 앱에 바로 띄워줍니다

바꾸는 설정은 아래 하나뿐입니다. `0` = 무음, `1` = 셔터음 원복. 사진·연락처 등 다른 정보는 읽지도 보내지도 않습니다.

```
system / csc_pref_camera_forced_shuttersound_key
```

## 빠른 시작

안드로이드 11 이상 삼성 갤럭시에서 동작합니다. 처음 설정은 약 5분 걸립니다.

1. [Releases](../../releases/latest)에서 `CameraMuteTtalkkagi.apk` 를 받아 설치합니다.
2. 앱의 안내대로 **개발자 옵션 → 무선 디버깅**을 켜고, 알림에서 페어링 코드를 입력합니다.
3. **[딸깍이 엔진 설치]** 를 누른 뒤 **[무음 적용]** 을 누릅니다.
4. 설정이 끝나면 무선 디버깅은 꺼도 됩니다.

사진과 함께 보는 자세한 순서는 **[사용설명서 (Wiki)](../../wiki)** 에 있습니다. 인쇄용 PDF는 [Releases](../../releases/latest)에 있습니다.

> 엔진을 설치할 때 '안전하지 않은 앱 차단됨' 창이 뜨면 **[세부정보 더보기] → [무시하고 설치하기]** 를 누르세요.
> '딸깍이 엔진'은 시스템 설정을 바꾸기 위해 옛 안드로이드 방식으로 만든 보조 앱이라 나오는 경고입니다.
> 화면이 없고, 같은 서명 키로 만든 '카메라 무음딸깍이' 앱만 조작할 수 있습니다.

## 주의

본인 소유 기기에만 사용하세요. 한국에서 카메라 셔터음은 법으로 강제된 규격이 아니라
**이동통신 사업자 자율 규약(TTA 표준)** 에 따른 것이라 설정 변경 자체가 불법은 아니지만,
**타인의 동의 없는 촬영은 성폭력처벌법 등으로 처벌될 수 있습니다.**
그로 인해 발생하는 문제에 대해 저작자는 책임지지 않습니다.

## 라이선스

```
Copyright (c) 2026 최승훈. All rights reserved.
https://gwchoi.com · gwchoi96@gmail.com
```

**소스 공개 소프트웨어이며 오픈소스가 아닙니다.** 소스는 투명성을 위해 공개합니다.

- ✅ 공식 배포처(이 저장소)에서 받은 앱을 본인 기기에 개인적으로 사용
- ✅ 소스 열람, 확인용으로 본인 PC에서 빌드
- ✅ 이 저장소 링크 공유
- ❌ 설치 파일·소스·설명서를 다른 사이트·커뮤니티·저장소에 다시 올려 배포
- ❌ 수정본·2차 저작물 배포, 다른 서명 키로 다시 서명해 배포
- ❌ 상업적 이용, 저작자 표시 삭제

자세한 내용은 [LICENSE](LICENSE)를 보세요. 함께 쓰인 제3자 구성요소(Conscrypt, Android Jetpack, Kotlin 등)는
각자의 라이선스를 따르며 [NOTICES.txt](app/src/main/assets/licenses/NOTICES.txt)에 정리돼 있습니다.
Galaxy, One UI, 빅스비는 삼성전자의 상표이며, 이 앱은 삼성전자와 관계가 없습니다.

<details>
<summary>개발자용: 직접 빌드하기</summary>

- JDK 17, Android SDK(platform 35)가 필요합니다.
- `local.properties` 에 `sdk.dir` 를 적고, 서명용 `keystore.properties`·키 파일을 직접 준비한 뒤 `gradlew assembleRelease` 를 실행합니다.
- `app` 모듈이 본 앱, `toggle` 모듈이 '딸깍이 엔진'(targetSdk 22, 화면 없음)입니다. 엔진 APK는 빌드 때 본 앱 안에 함께 들어갑니다.
- 무선 디버깅 페어링(SPAKE2)과 ADB 프로토콜은 외부 라이브러리 없이 직접 구현했습니다.

</details>
