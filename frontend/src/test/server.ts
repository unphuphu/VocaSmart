import { setupServer } from 'msw/node'

/** Server MSW dùng chung cho test; mỗi test tự khai báo handler bằng server.use(...). */
export const server = setupServer()
