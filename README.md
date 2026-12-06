<p align="center">
  <img src="https://raw.githubusercontent.com/wiki/seunghunchoi-dev/camera-mute-ttalkkagi/images/app_icon.png" width="110" alt="카메라 무음딸깍이 아이콘">
</p>

<h1 align="center">카메라 무음딸깍이</h1>

<p align="center">
  삼성 갤럭시의 <b>카메라 셔터음 강제 설정을 휴대폰만으로 해제</b>하는 안드로이드 앱<br>
  PC도 케이블도 루팅도 필요 없습니다. 무선 디버깅을 켜면 <b>버튼 한 번</b>으로 셔터음을 바꿀 수 있습니다.
</p>

<p align="center">
  녹도소프트(NokdoSoft) · 개인용 무료 배포<br>
  <b><a href="../../releases/latest">⬇ 다운로드</a></b> · <b><a href="../../releases/latest/download/CameraMuteTtalkkagi-Manual.pdf">📖 PDF 사용설명서</a></b> · <b><a href="../../wiki">웹 사용설명서</a></b>
</p>

## 특징

- **휴대폰 단독** — 휴대폰에 들어 있는 '무선 디버깅' 기능으로 스스로 설정을 바꿉니다
- **빠른 설정 타일** — 페어링한 뒤 무선 디버깅을 켜면 앱 버튼이나 빠른 설정 [무음딸깍이]에서 전환할 수 있습니다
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
3. **[무음 적용]** 을 누르고 카메라 앱을 완전히 닫았다 다시 엽니다.
4. 설정이 끝나면 무선 디버깅을 꺼도 됩니다. 다음에 셔터음 설정을 바꿀 때 다시 켜세요.

One UI 업데이트로 셔터음 설정이 초기화되면 무선 디버깅을 켠 뒤 **[무음 적용]** 을 다시 누르세요.

v2.1.3 이하에서 업데이트했다면 첫 실행의 Android 삭제 확인 창에서 기존 엔진을 삭제할 수 있습니다. 취소했다면 앱의 **[딸깍이 엔진 앱 정보 열기]** 에서 나중에 삭제할 수 있습니다. 앱이 삭제 전 상태를 확인했다면 **[이전 설정 다시 적용]** 버튼이 표시됩니다. 기존 페어링이 유효하면 다시 페어링할 필요는 없습니다.

## 주의

본인 소유 기기에만 사용하세요. 한국에서 카메라 셔터음은 법으로 강제된 규격이 아니라
**이동통신 사업자 자율 규약(TTA 표준)** 에 따른 것이라 설정 변경 자체가 불법은 아니지만,
**타인의 동의 없는 촬영은 성폭력처벌법 등으로 처벌될 수 있습니다.**
그로 인해 발생하는 문제에 대해 저작자는 책임지지 않습니다.

## 라이선스

```
Copyright (c) 2026 최승훈 (녹도소프트(NokdoSoft)). All rights reserved.
https://gwchoi.com · nokdosoft@gmail.com
```

**무단 배포 금지.** 앱과 설명서를 공유할 때는 공식 배포 링크를 이용해 주세요.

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
- 무선 디버깅 페어링(SPAKE2)과 ADB 프로토콜은 외부 라이브러리 없이 직접 구현했습니다.

</details>
