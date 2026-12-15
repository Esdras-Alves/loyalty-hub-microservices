import { extractBearerToken } from './auth.guard';

describe('extractBearerToken', () => {
  it.each([
    ['Bearer abc.def.ghi', 'abc.def.ghi'],
    ['bearer abc', 'abc'],
    ['Basic dXNlcjpwYXNz', undefined],
    ['Bearer', undefined],
    [undefined, undefined],
  ])('"%s" -> %s', (header, expected) => {
    expect(extractBearerToken(header)).toBe(expected);
  });
});
