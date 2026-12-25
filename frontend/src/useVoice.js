import { useRef, useState } from 'react'

const Recognition = window.SpeechRecognition ?? window.webkitSpeechRecognition

/** Speaking instead of typing, with the browser's own speech recognition. Browsers that have none get no button. */
export function useVoice(onWords) {
  const [listening, setListening] = useState(false)
  const recognition = useRef(null)

  function toggle() {
    if (listening) {
      recognition.current.stop()
      return
    }
    const ears = new Recognition()
    ears.lang = 'en-IN' // understands English and Hinglish as people speak it in India
    ears.interimResults = true
    ears.onresult = (event) => onWords([...event.results].map((result) => result[0].transcript).join(''))
    ears.onend = () => setListening(false) // also after an error, for example when the microphone is not allowed
    recognition.current = ears
    ears.start()
    setListening(true)
  }
  return { canListen: Boolean(Recognition), listening, toggle }
}
