# Caught on Camera

![Caught on Camera](src/main/resources/logo.png)

[Camera Mod](https://modrinth.com/mod/camera-mod) 애드온 (Minecraft 1.21.1, NeoForge). 사진이 어디서 언제 찍혔고 누가 찍혔는지 기억합니다.

![펼친 사진](docs/photo.png)

## 남는 기록
- **찍힌 것**: 화면에 실제로 보인 생물과 사람. 벽 뒤에 있거나 화면 밖이거나 너무 작게 찍힌 것은 빠지고, 확대하면 확대한 화면이 기준입니다. 이름표가 있으면 이름으로 남습니다.
- **장소**: 마을, 유적 같은 구조물 이름
- **지역**: 화면에 가장 많이 보인 생물군계
- **때**: 며칠째 언제인지와 날씨
- **좌표**: 찍은 사람에게만 보입니다. 서버 설정에서 아예 남기지 않게 할 수 있습니다.

이 모드를 넣기 전에 찍은 사진과 밖에서 올린 그림에는 기록이 없습니다. 사진을 복사하면 기록도 복사됩니다.

## 보는 곳
사진 아이템 설명, 손이나 앨범이나 독서대에서 펼친 사진, 벽에 걸린 액자를 바라볼 때. 모루에서 사진에 붙인 이름은 액자에 제목으로 나옵니다.

## 함께 쓰면 이어지는 모드 (없어도 됩니다)
- **Field Guide**: 찍은 생물과 식물(꽃, 버섯, 작물, 나무)이 도감에 등록됩니다. 서버 설정 `field_guide`로 끌 수 있습니다.
- **MineColonies** (Colony Dynasty 포함): 찍힌 정착지의 이름이 장소로 남습니다.
- **Rural Routes**: 찍힌 마을이나 정착지에 있는 무역소의 종류가 장소로 남습니다.

## 다른 모드에서 읽기
```java
PhotoRecords.get(stack).ifPresent(record -> {
    boolean mine = record.photographer().equals(player.getUUID());
    boolean here = record.showsSettlement(level.dimension(), colony.getID());
    boolean cow = record.showsEntity(ResourceLocation.withDefaultNamespace("cow"));
});
```
앨범은 `PhotoRecords.inAlbum(registries, album)`, 찍은 순간은 서버의 `PhotoTakenEvent`(`NeoForge.EVENT_BUS`)로 받습니다. 형식은 [PhotoRecord](src/main/java/com/neighborsbear/caughtoncamera/api/PhotoRecord.java)에 있습니다.

기록하지 않을 것은 태그 `caughtoncamera:not_recorded`(엔티티 종류, 구조물)로 더할 수 있습니다. 모드 구조물 이름은 언어 파일의 `structure.<모드>.<이름>`으로 번역합니다.

## 시험
- `./gradlew runTour`: 실제 월드에서 사진을 찍어 기록을 검사하고 화면을 `run-tour/screenshots`에 남깁니다.
- `./gradlew runServer -Palone`을 켜고 `./gradlew runRemote -Palone`: 연동 모드 없이 전용 서버에서 찍어 봅니다.
- `./gradlew runServer`를 켜고 `./gradlew runDuoA`와 `./gradlew runDuoB`를 함께: 두 사람이 같은 순간에 서로를 찍고 사진을 건넵니다. (`run/ops.json`에 Dev가 있어야 합니다)
- `./gradlew runTour -Pshowcase -Palone`: 소개 글에 쓰는 그림을 `run-showcase/screenshots`에 찍습니다.
- `-Pdynasty=<Colony Dynasty jar>`를 붙이면 Colony Dynasty와 MCA Reborn도 함께 켭니다.

클라이언트와 서버 모두 설치해야 합니다. Camera Mod의 코드와 그림은 들어 있지 않으며, Camera Mod 제작자와 관계없는 비공식 애드온입니다.

라이선스: [MIT](LICENSE). 로고는 게임에서 찍은 장면이며, 글꼴은 Anton(SIL OFL)입니다.
