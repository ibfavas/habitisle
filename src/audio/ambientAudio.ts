let context: AudioContext | undefined
let low: GainNode, wind: GainNode, rain: GainNode
let mood = 1
let chimes: number | undefined

function tone(frequency: number, volume: number, length: number, delay = 0) {
  if (!context || context.state !== 'running') return
  const oscillator = context.createOscillator()
  const envelope = context.createGain()
  const t = context.currentTime + delay
  oscillator.frequency.value = frequency
  envelope.gain.setValueAtTime(0, t)
  envelope.gain.linearRampToValueAtTime(volume, t + 0.009)
  envelope.gain.exponentialRampToValueAtTime(0.0001, t + length)
  oscillator.connect(envelope).connect(context.destination)
  oscillator.start(t)
  oscillator.stop(t + length + 0.01)
}

export function touchSound() {
  tone(580, 0.038, 0.09)
  tone(880, 0.019, 0.14, 0.018)
}

export function setMood(value: number) {
  mood = value
  if (!context) return
  wind.gain.setTargetAtTime(0.064 * mood, context.currentTime, 0.6)
  rain.gain.setTargetAtTime(0.032 * (1 - mood), context.currentTime, 0.6)
  low.gain.setTargetAtTime(0.025 * (1 - mood), context.currentTime, 0.6)
}

function start(ctx: AudioContext) {
  const buffer = ctx.createBuffer(1, ctx.sampleRate * 4, ctx.sampleRate)
  const data = buffer.getChannelData(0)
  for (let i = 0; i < data.length; i++) data[i] = Math.random() * 2 - 1
  const noise = ctx.createBufferSource()
  noise.buffer = buffer
  noise.loop = true
  function channel(source: AudioNode, frequency: number) {
    const filter = ctx.createBiquadFilter()
    filter.type = 'lowpass'
    filter.frequency.value = frequency
    const gain = ctx.createGain()
    gain.gain.value = 0
    source.connect(filter).connect(gain).connect(ctx.destination)
    return gain
  }
  wind = channel(noise, 440)
  rain = channel(noise, 3800)
  noise.start()
  const hum = ctx.createOscillator()
  hum.frequency.value = 82.4
  low = channel(hum, 160)
  hum.start()
  setMood(mood)
  chimes = window.setInterval(() => {
    const note = [523, 659, 784, 988, 1047][Math.floor(Math.random() * 5)]
    tone(note, 0.018 * mood + 0.0001, 2.8)
    tone(note * 2, 0.005 * mood + 0.0001, 1.6)
  }, 5700)
}

export function enableAudio(enabled: boolean) {
  if (enabled) {
    if (!context) {
      context = new AudioContext()
      start(context)
    }
    if (context.state === 'suspended') void context.resume()
  } else if (context) {
    window.clearInterval(chimes)
    void context.close()
    context = undefined
  }
}
