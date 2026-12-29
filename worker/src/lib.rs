use serde_json::{Value, json};
use std::{path::PathBuf, time::Duration};
use tokio::time::timeout;
use wx_ime_sdk::{
    Client, ClientOptions, ClipboardContent, PairingSession, PairingUpdate, ReceivedId,
};

const MAX_TEXT_BYTES: usize = 192 * 1024;
type Error = Box<dyn std::error::Error>;

struct Worker {
    client: Client,
    pairing: Option<PairingSession>,
    candidate: Option<String>,
    receipt: Option<ReceivedId>,
}

impl Worker {
    async fn cancel(&mut self) -> Result<(), Error> {
        self.candidate = None;
        if let Some(mut active) = self.pairing.take() {
            active.cancel().await?;
        }
        Ok(())
    }

    async fn command(&mut self, input: Value) -> Result<Value, Error> {
        match input["op"].as_str() {
            Some("status") => {
                let own = self.client.local_device().await?.uin;
                let group = self.client.group().await?;
                let peers: Vec<_> = group
                    .into_iter()
                    .flat_map(|g| g.devices)
                    .filter(|device| device.uin != own)
                    .map(|device| device.name)
                    .collect();
                Ok(json!({"paired": !peers.is_empty(), "peers": peers}))
            }
            Some("issue") => {
                self.cancel().await?;
                if self.client.devices().await?.len() > 1 {
                    return Err("当前身份已配对".into());
                }
                let pairing = self.client.request_pairing_code().await?;
                let code = pairing.code().ok_or("未收到配对码")?.expose().to_owned();
                self.pairing = Some(pairing);
                Ok(json!({"code": code}))
            }
            Some("pair_state") => {
                let Some(pairing) = self.pairing.as_mut() else {
                    return Ok(json!({"pair_state": "idle"}));
                };
                match pairing.next_update().await? {
                    PairingUpdate::AwaitingPeer => Ok(json!({"pair_state": "waiting"})),
                    PairingUpdate::ConfirmationRequired { peer_name, .. } => {
                        self.candidate = Some(peer_name.clone());
                        Ok(json!({"pair_state": "confirm", "peer": peer_name}))
                    }
                    _ => {
                        self.pairing = None;
                        self.candidate = None;
                        Ok(json!({"pair_state": "expired"}))
                    }
                }
            }
            Some("confirm") => {
                let approved = input["peer"]
                    .as_str()
                    .filter(|s| !s.is_empty())
                    .ok_or("请先核对设备名称")?;
                if Some(approved) != self.candidate.as_deref() {
                    return Err("待确认设备已变化".into());
                }
                let pairing = self.pairing.as_mut().ok_or("配对已失效")?;
                match pairing.next_update().await? {
                    PairingUpdate::ConfirmationRequired { peer_name, .. }
                        if peer_name == approved =>
                    {
                        ()
                    }
                    _ => return Err("待确认设备已变化".into()),
                }
                let (_, peer) = pairing.confirm().await?;
                self.pairing = None;
                self.candidate = None;
                Ok(json!({"paired": true, "peers": [peer.name]}))
            }
            Some("cancel") => {
                self.cancel().await?;
                Ok(json!({}))
            }
            Some("send") => {
                let text = input["text"]
                    .as_str()
                    .filter(|s| !s.trim().is_empty() && s.len() <= MAX_TEXT_BYTES)
                    .ok_or("仅支持 192 KiB 以内的纯文本")?;
                self.client.send_text(text).await?;
                Ok(json!({"sent": true}))
            }
            Some("send_image") => {
                let path = PathBuf::from(input["path"].as_str().ok_or("没有图片")?);
                self.client.send_image(&path).await?;
                Ok(json!({"sent": true}))
            }
            Some("poll") => {
                let Some(received) = self.client.poll_clipboard_once().await? else {
                    return Ok(json!({}));
                };
                let mut payload = match received.content {
                    ClipboardContent::Text(text)
                        if !text.trim().is_empty() && text.len() <= MAX_TEXT_BYTES =>
                    {
                        json!({"text": text})
                    }
                    ClipboardContent::Image(image) => {
                        // Java stages a private copy before ack releases the SDK cache.
                        json!({"image": image.path})
                    }
                    _ => {
                        self.client.acknowledge(received.id).await?;
                        return Ok(json!({}));
                    }
                };
                let token = receipt_token(&received.id);
                self.receipt = Some(received.id);
                payload["receipt"] = json!(token);
                Ok(payload)
            }
            Some("ack") => {
                if let Some(receipt) = &self.receipt {
                    if input["receipt"].as_str() == Some(receipt_token(receipt).as_str()) {
                        self.client.acknowledge(receipt.clone()).await?;
                        self.receipt = None;
                    }
                }
                Ok(json!({}))
            }
            _ => Err("未知操作".into()),
        }
    }
}

fn receipt_token(receipt: &ReceivedId) -> String {
    format!(
        "{}:{}:{}",
        receipt.group(),
        receipt.version(),
        receipt.from_uin()
    )
}

use jni::JNIEnv;
use jni::objects::{JByteArray, JClass, JString};
use jni::sys::jbyteArray;
use std::sync::{Mutex, OnceLock};
use tokio::runtime::{Builder, Runtime};

struct Engine {
    runtime: Runtime,
    worker: Option<Worker>,
    directory: PathBuf,
}

impl Engine {
    fn new(directory: PathBuf) -> Result<Self, Error> {
        let runtime = Builder::new_current_thread().enable_all().build()?;
        Ok(Self {
            runtime,
            worker: None,
            directory,
        })
    }

    fn request(&mut self, request: Value) -> Result<Value, Error> {
        if request["op"] == "close" {
            if let Some(worker) = self.worker.take() {
                self.runtime.block_on(worker.client.shutdown())?;
            }
            return Ok(json!({}));
        }
        self.runtime.block_on(async {
            if self.worker.is_none() {
                let client = timeout(
                    Duration::from_secs(10),
                    Client::open(ClientOptions::new(
                        self.directory.clone(),
                        "搜狗 · 快贴同步",
                    )),
                )
                .await
                .map_err(|_| "连接服务超时")??;
                self.worker = Some(Worker {
                    client,
                    pairing: None,
                    candidate: None,
                    receipt: None,
                });
            }
            let worker = self.worker.as_mut().ok_or("同步组件未初始化")?;
            if request["op"] == "reconnect" {
                timeout(Duration::from_secs(8), worker.client.reconnect())
                    .await
                    .map_err(|_| "重新连接超时")??;
                return Ok(json!({}));
            }
            let seconds = match request["op"].as_str() {
                Some("send_image" | "poll") => 35,
                _ => 8,
            };
            timeout(Duration::from_secs(seconds), worker.command(request))
                .await
                .map_err(|_| "请求超时，请检查对端结果")?
        })
    }
}

static ENGINE: OnceLock<Mutex<Option<Engine>>> = OnceLock::new();

fn dispatch(directory: PathBuf, request: Value) -> Result<Value, Error> {
    let mut guard = ENGINE
        .get_or_init(|| Mutex::new(None))
        .lock()
        .map_err(|_| "同步组件不可用")?;
    if let Some(engine) = guard.as_ref() {
        if engine.directory != directory {
            return Err("身份目录变化".into());
        }
    } else {
        if request["op"] == "close" {
            return Ok(json!({}));
        }
        *guard = Some(Engine::new(directory)?);
    }
    guard.as_mut().ok_or("同步组件未初始化")?.request(request)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_local_kwikpaste_sogou_NativeTransport_dispatch(
    mut env: JNIEnv,
    _class: JClass,
    directory: JString,
    request: JByteArray,
) -> jbyteArray {
    let response = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let result = (|| -> Result<Value, Error> {
            let path: String = env.get_string(&directory)?.into();
            let bytes = env.convert_byte_array(&request)?;
            let mut reply = dispatch(path.into(), serde_json::from_slice(&bytes)?)?;
            reply["ok"] = json!(true);
            Ok(reply)
        })();
        result.unwrap_or_else(|error| json!({"ok": false, "error": error.to_string()}))
    }))
    .unwrap_or_else(|_| json!({"ok": false, "error": "同步组件异常"}));
    match serde_json::to_vec(&response)
        .ok()
        .and_then(|bytes| env.byte_array_from_slice(&bytes).ok())
    {
        Some(bytes) => bytes.into_raw(),
        None => std::ptr::null_mut(),
    }
}
