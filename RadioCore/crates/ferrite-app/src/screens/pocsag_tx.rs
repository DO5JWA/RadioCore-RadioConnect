
 //! RadioCore: POCSAG transmit screen.

use super::shared::*;
use super::{Cx, Hints, View};
use crate::chan::ChannelStore;
use crate::keys::{KeyEvent, Press};
use crate::{App, Screen};
use ferrite_core::keys::Key;
use ferrite_ui::assets::*;
use ferrite_ui::gfx::*;
use ferrite_ui::panel::Panel;
use ferrite_ui::text::{Buf, Bytes};
use ferrite_ui::widgets as w;
use ufmt::uwrite;

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub struct PocsagTx {
    pub slot: u8,
    pub baud: u16,
    pub ric: u32,
    pub function: u8,
    pub power: u8,
    pub alpha: bool,
    pub cursor: u8,
    pub confirm: bool,
    pub message: [u8; 80],
    pub message_len: u8,
}

impl Default for PocsagTx {
    fn default() -> Self {
        Self {
            slot: 2,
            baud: 1200,
            ric: 0,
            function: 3,
            power: 0,
            alpha: true,
            cursor: 0,
            confirm: false,
            message: [0; 80],
            message_len: 0,
        }
    }
}

impl PocsagTx {
    fn send(self, app: &mut App) {
        let message =
            &self.message[..self.message_len as usize];

        if let Err(why) = super::transmit::pocsag_send(
            app,
            self.slot,
            self.power,
            self.baud,
            self.ric,
            self.function,
            self.alpha,
            message,
        ) {
            app.show_toast(
                b"POCSAG TX",
                why.as_bytes(),
                false,
            );
        }
    }
}
impl View for PocsagTx {
    fn name(self) -> &'static str {
        "POCSAG TX"
    }

    fn key(
        mut self,
        app: &mut App,
        e: KeyEvent,
        st: &impl ChannelStore,
    ) {
        use Press::*;
                use ferrite_core::msg::PocsagTxStatus;

        if matches!(
            app.pocsag_tx_status,
            PocsagTxStatus::Preparing
                | PocsagTxStatus::Sending
        ) {
            if (e.key, e.press) == (Key::Exit, Short) {
                super::transmit::pocsag_cancel(app);
            }
            return;
        }

        if self.confirm {
            match (e.key, e.press) {
                (Key::Menu, Short) => {}
                (Key::Exit, Short) => {
                    self.confirm = false;
                    app.screen = Screen::PocsagTx(self);
                    return;
                }
                _ => {
                    self.confirm = false;
                    app.screen = Screen::PocsagTx(self);
                    return;
                }
            }
        }

        match (e.key, e.press) {
            (Key::Up, Short | Repeat) => {
                self.cursor =
                    (self.cursor + 7) % 8;
            }
            (Key::Down, Short | Repeat) => {
                self.cursor =
                    (self.cursor + 1) % 8;
            }
            (Key::Left, Short | Repeat) => {
                return self.knob(app, -1, st);
            }
            (Key::Right, Short | Repeat) => {
                return self.knob(app, 1, st);
            }
            (Key::Exit, Short) => {
                app.back();
                return;
            }
                        (Key::Menu, Short) => {
               use super::nav::Dest;
use super::text::TextFor;

match self.cursor {
    2 => {
    app.text = format_ric(self.ric);
    app.open(Dest::Text(TextFor::PocsagRic));
    return;
}
    6 => {
    app.pocsag_text = Buf::from(
        &self.message[..self.message_len as usize]
    );
    app.open(Dest::Text(TextFor::PocsagMessage));
    return;
}
                    7 => {
                        if self.confirm {
                            self.confirm = false;
                            self.send(app);
                        } else {
                            self.confirm = true;
                        }
                    }
                    _ => {}
                }
            }
            _ => return,
        }

        app.screen = Screen::PocsagTx(self);
    }

    fn knob(
        mut self,
        app: &mut App,
        d: i32,
        _st: &impl ChannelStore,
    ) {
                if self.confirm
            || matches!(
                app.pocsag_tx_status,
                ferrite_core::msg::PocsagTxStatus::Preparing
                    | ferrite_core::msg::PocsagTxStatus::Sending
            )
        {
            return;
        }
        match self.cursor {
            0 => {
                self.slot =
                    (self.slot as i32 + d)
                        .rem_euclid(3) as u8;
            }
            1 => {
    let rates = [512u16, 1200, 2400];

    let index = match self.baud {
        512 => 0i32,
        1200 => 1,
        2400 => 2,
        _ => 1,
    };

    self.baud = rates[
        (index + d).rem_euclid(3) as usize
    ];
}
            2 => {
                self.ric =
                    (self.ric as i64 + d as i64)
                        .clamp(0, 2_097_151) as u32;
            }
            3 => {
                self.function =
                    (self.function as i32 + d)
                        .rem_euclid(4) as u8;
            }
            4 => self.alpha = !self.alpha,
            5 => {
                self.power =
                    (self.power as i32 + d)
                        .rem_euclid(3) as u8;
            }
            _ => {}
        }

        self.confirm = false;
        app.screen = Screen::PocsagTx(self);
    }

    fn render(
        self,
        app: &mut App,
        lcd: &mut impl Panel,
        _cx: &Cx<impl ChannelStore>,
    ) {
        let freq = super::transmit::tx_freq(app, self.slot);

        if !app.dirty(
            R_FRAME,
            Mix::new()
                .any(&self)
                .h(&freq)
                .h(&(app.pocsag_tx_status as u8))
                .get(),
        ) {
            return;
        }

        let mut vfo = Buf::<32>::new();
        let f = w::freq3(freq);

        let _ = ufmt::uwrite!(
            vfo,
            "{}  {}",
            ["A", "B", "C"][self.slot as usize],
            Bytes(f.as_bytes())
        );

        let mut baud = Buf::<16>::new();
        let _ = ufmt::uwrite!(baud, "{}", self.baud);

        let ric = format_ric(self.ric);

        let function: &[u8] = [
            b"0 (A)",
            b"1 (B)",
            b"2 (C)",
            b"3 (D)",
        ][self.function as usize];

        let kind: &[u8] = if self.alpha {
            b"Alpha"
        } else {
            b"Numeric"
        };

        let power: &[u8] = [
            b"LOW".as_slice(),
            b"MID".as_slice(),
            b"HIGH".as_slice(),
        ][self.power as usize];

                use ferrite_core::msg::PocsagTxStatus;

        let status: &[u8] = match app.pocsag_tx_status {
            PocsagTxStatus::Preparing => b"Preparing...",
            PocsagTxStatus::Sending => b"Sending...",
            _ if self.confirm => b"Confirm OK",
            PocsagTxStatus::Completed => b"Sent",
            PocsagTxStatus::Cancelled => b"Cancelled",
            PocsagTxStatus::Refused => b"Refused",
            PocsagTxStatus::Timeout => b"Timeout",
            PocsagTxStatus::Idle => b"OK",
        };
         let mut message_count = Buf::<16>::new();

        let _ = uwrite!(
            message_count,
            "{}/80 chars",
            self.message_len
        );
        let rows: [(&[u8], &[u8]); 8] = [
            (b"VFO", vfo.as_bytes()),
            (b"Baud rate", baud.as_bytes()),
            (b"RIC", ric.as_bytes()),
            (b"Function", function),
            (b"Type", kind),
            (b"TX Power", power),
                        (b"Message", message_count.as_bytes()),
            (b"SEND", status),
        ];

        ferrite_ui::canvas::banded(
            lcd,
            0,
            22,
            240,
            w::HINT_Y - 22,
            BG,
            |lcd| {
                lcd.text4(
                    8, 43,
                    b"POCSAG TX",
                    &UI_15B,
                    TEXT, BG,
                );

                for (i, (label, value)) in
                    rows.iter().enumerate()
                {
                    let y = 52 + i as i32 * 29;

                    let color =
                        if i == self.cursor as usize {
                            BLUE
                        } else {
                            TEXT
                        };

                    lcd.text4(
                        8, y + 18,
                        label,
                        &UI_12B,
                        color, BG,
                    );

                    let width =
                        text4_width(value, &UI_12);

                    lcd.text4(
                        232 - width,
                        y + 18,
                        value,
                        &UI_12,
                        color, BG,
                    );
                }
            },
        );
    }

        fn hints(self, _app: &App) -> Hints {
        Hints::new(&[
            ("Up/Dn", "Select"),
            ("Knob", "Edit"),
            ("OK", "Open"),
        ])
    }
}
// RadioCore: display RIC as seven decimal digits.
fn format_ric(mut ric: u32) -> Buf<16> {
    let mut digits = [b'0'; 7];

    for digit in digits.iter_mut().rev() {
        *digit = b'0' + (ric % 10) as u8;
        ric /= 10;
    }

    Buf::from(&digits[..])
}