import { ApiClient } from '../common/ApiClient';
import { DuckDB } from '../common/DuckDB';
import { LocalMessage } from '../common/Models';

@Entry
@Component
struct Index {
  @State apiStatus: string = '检测中';
  @State apiLatency: number = 0;
  @State siteVersion: string = '0.1.0';
  @State localCount: number = 0;
  @State events: string[] = [];
  private api: ApiClient = new ApiClient();
  private db: DuckDB = new DuckDB();

  aboutToAppear(): void {
    this.bootstrap();
  }

  private async bootstrap(): Promise<void> {
    await this.db.open();
    await this.db.setSyncState('schema', 'duckdb-v1');
    await this.refreshLocalCount();
    this.pushEvent('DuckDB 本地库已就绪（预览模式使用内存驱动）');
    await this.checkApi();
  }

  private pushEvent(text: string): void {
    const next: string[] = [`${new Date().toLocaleTimeString()}  ${text}`];
    for (let i = 0; i < this.events.length && i < 5; i++) {
      next.push(this.events[i]);
    }
    this.events = next;
  }

  private async checkApi(): Promise<void> {
    this.apiStatus = '检测中';
    const started = Date.now();
    try {
      const health = await this.api.health();
      const site = await this.api.siteConfig();
      this.apiLatency = Date.now() - started;
      this.siteVersion = site.version;
      this.apiStatus = health.status === 'ok' ? 'API 正常' : 'API 异常';
      this.pushEvent(`云端健康检查完成：${this.apiStatus}，${this.apiLatency}ms`);
    } catch (error) {
      this.apiStatus = 'API 未连接';
      this.apiLatency = 0;
      this.pushEvent(`云端连接失败：${(error as Error).message}`);
    }
  }

  private async refreshLocalCount(): Promise<void> {
    const list = await this.db.recentMessages(100);
    this.localCount = list.length;
  }

  private async saveLocal(): Promise<void> {
    const now = Date.now();
    const message = new LocalMessage(
      `local-${now}`,
      'demo-conversation',
      1000,
      'text',
      '来自 ArkUI-X 客户端的本地消息',
      now,
      true
    );
    await this.db.insertMessage(message);
    await this.db.setSyncState('last_local_write', `${now}`);
    await this.refreshLocalCount();
    this.pushEvent('已写入 DuckDB 本地消息表');
  }

  @Builder
  private stackItem(title: string, tech: string, desc: string) {
    Column() {
      Text(title)
        .fontSize(17)
        .fontWeight(FontWeight.Bold)
        .fontColor('#EEF6FF')
      Text(tech)
        .fontSize(12)
        .fontColor('#44D9FF')
        .margin({ top: 4 })
      Text(desc)
        .fontSize(12)
        .fontColor('#8FA6BD')
        .lineHeight(20)
        .margin({ top: 8 })
    }
    .alignItems(HorizontalAlign.Start)
    .width('100%')
    .padding(16)
    .margin({ bottom: 10 })
    .backgroundColor('#0D1A2B')
    .borderRadius(14)
  }

  build() {
    Column() {
      Row() {
        Text('888')
          .width(46)
          .height(46)
          .textAlign(TextAlign.Center)
          .fontSize(15)
          .fontWeight(FontWeight.Bold)
          .fontColor('#071108')
          .backgroundColor('#9DFF5A')
          .borderRadius(12)
        Column() {
          Text('888.zmvip.cn')
            .fontSize(17)
            .fontWeight(FontWeight.Bold)
            .fontColor('#EEF6FF')
          Text('ArkUI-X · Android / HarmonyOS / iOS')
            .fontSize(10)
            .fontColor('#8FA6BD')
            .margin({ top: 3 })
        }
        .alignItems(HorizontalAlign.Start)
        .margin({ left: 10 })
        Blank()
        Text(this.apiStatus)
          .fontSize(11)
          .fontColor(this.apiStatus === 'API 正常' ? '#9DFF5A' : '#FFB86B')
          .padding({ left: 10, right: 10, top: 6, bottom: 6 })
          .backgroundColor('#0D1A2B')
          .borderRadius(999)
      }
      .width('100%')
      .padding({ left: 18, right: 18, top: 18, bottom: 12 })

      Scroll() {
        Column() {
          Text('一次重写，三端同源。')
            .width('100%')
            .fontSize(30)
            .fontWeight(FontWeight.Bold)
            .fontColor('#EEF6FF')
            .margin({ top: 10 })
          Text('为原 888.zmvip.cn 迁移准备的新一代跨端客户端。ArkTS 共享业务与页面，云端 PostgreSQL 主库，端侧 DuckDB 离线缓存。')
            .width('100%')
            .fontSize(13)
            .fontColor('#8FA6BD')
            .lineHeight(22)
            .margin({ top: 10, bottom: 18 })

          Row() {
            Column() {
              Text(`${this.apiLatency}`)
                .fontSize(24)
                .fontWeight(FontWeight.Bold)
                .fontColor('#9DFF5A')
              Text('API 延迟 ms')
                .fontSize(10)
                .fontColor('#8FA6BD')
                .margin({ top: 2 })
            }
            .layoutWeight(1)
            .alignItems(HorizontalAlign.Start)

            Column() {
              Text(this.siteVersion)
                .fontSize(20)
                .fontWeight(FontWeight.Bold)
                .fontColor('#44D9FF')
              Text('云端版本')
                .fontSize(10)
                .fontColor('#8FA6BD')
                .margin({ top: 2 })
            }
            .layoutWeight(1)
            .alignItems(HorizontalAlign.Start)

            Column() {
              Text(`${this.localCount}`)
                .fontSize(24)
                .fontWeight(FontWeight.Bold)
                .fontColor('#EEF6FF')
              Text('DuckDB 本地消息')
                .fontSize(10)
                .fontColor('#8FA6BD')
                .margin({ top: 2 })
            }
            .layoutWeight(1)
            .alignItems(HorizontalAlign.Start)
          }
          .width('100%')
          .padding(16)
          .backgroundColor('#0D1A2B')
          .borderRadius(16)

          Row() {
            Button('刷新 API 状态')
              .layoutWeight(1)
              .height(44)
              .fontSize(13)
              .fontColor('#071108')
              .backgroundColor('#9DFF5A')
              .onClick(() => {
                this.checkApi();
              })
            Button('写入本地 DuckDB')
              .layoutWeight(1)
              .height(44)
              .fontSize(13)
              .fontColor('#EEF6FF')
              .backgroundColor('#13253A')
              .margin({ left: 10 })
              .onClick(() => {
                this.saveLocal();
              })
          }
          .width('100%')
          .margin({ top: 14, bottom: 22 })

          Text('TECH STACK')
            .width('100%')
            .fontSize(10)
            .fontWeight(FontWeight.Bold)
            .fontColor('#44D9FF')
            .letterSpacing(3)
            .margin({ bottom: 10 })
          this.stackItem('Web 端', 'Vue 3 + Vite + TypeScript', '响应式门户，后续承载用户中心与业务后台。')
          this.stackItem('后端', 'Go + REST + PostgreSQL', '独立 API，默认监听 127.0.0.1:18081，由 Nginx 反代。')
          this.stackItem('客户端', 'ArkUI-X + ArkTS', '一套代码面向 Android、HarmonyOS、iOS。')
          this.stackItem('端侧数据库', 'DuckDB', '本地会话与消息缓存，弱网离线可读。')

          Text('EVENT LOG')
            .width('100%')
            .fontSize(10)
            .fontWeight(FontWeight.Bold)
            .fontColor('#44D9FF')
            .letterSpacing(3)
            .margin({ top: 12, bottom: 10 })
          Column() {
            ForEach(this.events, (item: string) => {
              Text(item)
                .width('100%')
                .fontSize(11)
                .fontColor('#9FB4C8')
                .lineHeight(19)
            })
          }
          .width('100%')
          .padding(14)
          .backgroundColor('#081321')
          .borderRadius(12)
          .margin({ bottom: 20 })
        }
        .width('100%')
        .padding({ left: 18, right: 18 })
      }
      .layoutWeight(1)
      .scrollBar(BarState.Off)
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#07111F')
  }
}
